# Code Walkthrough — Mobile (Kotlin / Compose)

คู่มือสำหรับคนที่ไม่ได้แตะ Android/Kotlin มาสักพัก ใช้ doc นี้เป็นแผนที่ตอนกลับมาดูโค้ด

> ทุก path ในเอกสารนี้สัมพัทธ์กับ `mobile/`

## 1. ผังโครงโปรเจกต์ (รู้ก่อนค่อยอ่าน)

```
app/src/main/
├── AndroidManifest.xml         ── ประกาศ Application + Activity + Service ให้ระบบ Android รู้จัก
├── java/com/allnow/payments/
│   ├── PaymentsApp.kt          ── จุดเริ่มของ process (Application class) เปิด Hilt
│   ├── MainActivity.kt         ── จุดเริ่มของหน้าจอ ใส่ Compose tree ลงไป
│   ├── data/
│   │   ├── api/PaymentsApi.kt  ── Retrofit interface = สัญญากับ backend
│   │   ├── api/dto/Dtos.kt     ── โครงข้อมูล request/response (kotlinx.serialization)
│   │   └── repository/PaymentRepository.kt  ── ห่อ API ให้ ViewModel เรียกง่าย
│   ├── di/NetworkModule.kt     ── บอก Hilt ว่าจะสร้าง Retrofit / OkHttp / Json อย่างไร
│   ├── domain/Payment.kt       ── enum/รูปแบบของ business logic (state ของ payment)
│   ├── ui/
│   │   ├── theme/              ── สี + Typography + ตัวห่อ MaterialTheme
│   │   ├── navigation/AppNavGraph.kt        ── ระบบเส้นทางระหว่างหน้า
│   │   ├── checkout/CheckoutScreen.kt+VM    ── หน้ากรอกยอด+กดสร้าง QR
│   │   └── payment/Screen+VM+UiState         ── หน้าแสดง QR + นับถอยหลัง + รอผล
│   ├── push/PaymentsFirebaseService.kt      ── รอรับ FCM message (stub)
│   └── util/QrEncoder.kt        ── แปลง payload string → Bitmap QR
└── res/
    ├── values/strings.xml      ── ข้อความภาษาอังกฤษ
    ├── values-th/strings.xml   ── ข้อความภาษาไทย
    ├── values/themes.xml       ── theme system (ไม่ใช่ Compose theme — อันนี้สำหรับ status bar/launch)
    └── mipmap-anydpi-v26/      ── launcher icon
```

**กฎง่ายๆ ขณะอ่าน:**

- `data/` = "คุยกับโลกภายนอก" (network, DB ในอนาคต)
- `domain/` = "กฎของธุรกิจ" (ไม่ขึ้นกับ Android หรือ network)
- `ui/` = "วาดบนหน้าจอ + ตอบสนอง user"
- `di/` = "บอก Hilt ว่าใครพึ่งใคร"

## 2. Mental model ของ flow ทั้งหมด

```
   User tap                         Update state
      │                                   ▲
      ▼                                   │
 ┌─────────┐ event ┌──────────┐ call ┌───────────┐ HTTP ┌───────────┐
 │ Screen  │──────▶│ViewModel │─────▶│Repository │─────▶│  Backend  │
 │(Composable)     └──────────┘      └───────────┘      └───────────┘
 └─────────┘ ◀────── observes StateFlow ◀──── update _state.value
```

อ่านโค้ด **3 ชั้น** นี้แล้วเข้าใจทั้งระบบ:
1. **Screen** (`*Screen.kt`) — UI, declarative ไม่มี logic ที่ซับซ้อน
2. **ViewModel** (`*ViewModel.kt`) — state machine + ตัดสินใจ
3. **Repository / API** — เปลี่ยน HTTP เป็น Kotlin function

## 3. ไล่ flow จริง: "กดสร้าง QR → เห็นผลจ่ายเงิน"

ตามนี้ทีละไฟล์ ใช้ `⌘ + click` (Mac) บน Android Studio เพื่อกระโดดตาม

### Step 1 — User กดปุ่ม "สร้าง QR"
`ui/checkout/CheckoutScreen.kt`

```kotlin
Button(
    onClick = { vm.createPayment(onPaymentCreated) },   // ← ตามที่นี่
    ...
)
```

`vm` คือ `CheckoutViewModel` ได้มาจาก `hiltViewModel()` — Hilt สร้างให้อัตโนมัติ

### Step 2 — ViewModel ทำงาน
`ui/checkout/CheckoutViewModel.kt`

```kotlin
fun createPayment(onCreated: (paymentId: String) -> Unit) {
    val s = _state.value
    val amountSatang = (s.amountBaht.toLongOrNull() ?: 0L) * 100
    // ... validate ...

    _state.update { it.copy(isLoading = true, error = null) }
    viewModelScope.launch {                              // ← เปิด coroutine
        runCatching {
            repo.createPayment(orderId = s.orderId, amountSatang = amountSatang)
        }.onSuccess { resp ->
            _state.update { it.copy(isLoading = false) }
            onCreated(resp.paymentId)                    // ← navigate ต่อ
        }.onFailure { e ->
            _state.update { it.copy(isLoading = false, error = e.message) }
        }
    }
}
```

**สิ่งที่ควรสังเกต:**
- `_state.value` คือ snapshot ปัจจุบันของ UI state
- `_state.update { ... }` คือ "เปลี่ยน state แบบ thread-safe" — UI จะ rerender อัตโนมัติ
- `viewModelScope.launch { ... }` คือเปิด coroutine ผูกอายุกับ ViewModel (ViewModel ตาย → coroutine ตามไป)
- `runCatching` = try/catch แบบ Kotlin

### Step 3 — Repository เรียก API
`data/repository/PaymentRepository.kt`

```kotlin
suspend fun createPayment(
    orderId: String,
    amountSatang: Long,
    idempotencyKey: String = UUID.randomUUID().toString(),
): PaymentResponse =
    api.createPayment(
        idempotencyKey = idempotencyKey,
        body = CreatePaymentRequest(orderId, amountSatang),
    )
```

- `suspend fun` = ฟังก์ชันที่หยุดรอ I/O ได้ (เรียกได้จาก coroutine เท่านั้น)
- Repository ขณะนี้บางมาก ไว้ขยายตอนเพิ่ม cache / offline

### Step 4 — Retrofit ส่ง HTTP
`data/api/PaymentsApi.kt`

```kotlin
interface PaymentsApi {
    @POST("v1/payments")
    suspend fun createPayment(
        @Header("Idempotency-Key") idempotencyKey: String,
        @Body body: CreatePaymentRequest,
    ): PaymentResponse
}
```

Retrofit จะอ่าน annotations แล้วประกอบ HTTP request ให้เอง

### Step 5 — OkHttp interceptor เพิ่ม header
`di/NetworkModule.kt`

```kotlin
private class UserIdInterceptor : okhttp3.Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val req = chain.request().newBuilder()
            .header("x-user-id", DEV_USER_ID)  // stub — รอ real auth
            .build()
        return chain.proceed(req)
    }
}
```

**ทุก request ที่ผ่าน Retrofit จะวิ่งผ่าน interceptor ตัวนี้ก่อน**

ส่วน base URL อยู่ที่ `BuildConfig.API_BASE_URL` ซึ่ง gradle generate มาจาก `app/build.gradle.kts`:
```kotlin
buildConfigField("String", "API_BASE_URL", "\"http://10.0.2.2:3000/\"")
```
(`10.0.2.2` คือ host machine จากในมุมของ Android emulator)

### Step 6 — Response ย้อนกลับ → navigate
ใน Step 2 callback `onCreated(resp.paymentId)` วิ่งกลับมาเรียก lambda ที่ `CheckoutScreen` ส่งให้

```kotlin
// CheckoutScreen.kt
CheckoutScreen(
    onPaymentCreated = { paymentId ->
        nav.navigate(Routes.payment(paymentId))   // เปลี่ยนหน้า
    },
)
```

Lambda นี้ส่งต่อมาจาก `AppNavGraph.kt`

### Step 7 — หน้า Payment ขึ้น → โหลด + ลูป polling
`ui/payment/PaymentScreen.kt`

```kotlin
LaunchedEffect(paymentId) { vm.load(paymentId) }  // วิ่งครั้งเดียวต่อ paymentId
```

`PaymentViewModel.load()` ดึง state จาก backend → ถ้า `pending` ก็เริ่ม `startPolling()`:

```kotlin
private fun startPolling() {
    pollJob?.cancel()
    pollJob = viewModelScope.launch {
        while (true) {
            delay(POLL_INTERVAL_MS)   // 3 วินาที
            // ... ดึง status ใหม่ ...
            if (status == PAID) {
                _state.value = PaymentUiState.Success(...)
                return@launch          // ออกจาก coroutine
            }
            // ฯลฯ
        }
    }
}
```

UI อ่าน state ด้วย:
```kotlin
val state by vm.state.collectAsStateWithLifecycle()
```
ทุกครั้งที่ `_state.value` เปลี่ยน ใน ViewModel → Compose จะ rerender หน้าใหม่อัตโนมัติ

### Step 8 — `when (state)` วาดตามสถานะ
`PaymentScreen.kt`

```kotlin
when (val s = state) {
    is PaymentUiState.Loading        -> CircularProgressIndicator()
    is PaymentUiState.AwaitingPayment -> AwaitingView(state = s, ...)
    is PaymentUiState.Success         -> ResultView("ชำระเงินสำเร็จ", ...)
    PaymentUiState.Expired            -> ResultView("QR หมดอายุ", ...)
    PaymentUiState.Cancelled          -> ResultView("ยกเลิกแล้ว", ...)
    is PaymentUiState.Failed          -> ResultView(...)
}
```

`PaymentUiState` คือ **sealed interface** — compiler บังคับให้คุณ handle ทุก case (เผลอลืม → compile error)

## 4. Kotlin concepts ที่จะเจอบ่อยในโค้ดนี้

| สิ่งที่เห็น | คือ | ทำไมต้องใช้ |
|---|---|---|
| `data class Foo(val x: Int)` | immutable record + auto `equals`/`hashCode`/`copy` | ทำ state, DTO |
| `sealed interface Foo { data object A; data class B(...) }` | algebraic type — ทุก subtype รวมในไฟล์เดียว | state machine ที่ compiler check ได้ |
| `enum class` | constants ที่มี method ได้ | `PaymentStatus` |
| `object Routes { ... }` | singleton (เหมือน `static class`) | grouping const + helper |
| `val x: T by ...` | property delegate | `collectAsStateWithLifecycle()`, `remember` |
| `it.copy(field = newValue)` | "เปลี่ยน field เดียว" บน data class | immutable update |
| `?.` `?:` `!!` | null safety: safe-call, elvis (default), force-unwrap | ลดบั๊ก NPE |
| `suspend fun` | ฟังก์ชันหยุดรอได้ ต้องเรียกใน coroutine | network/IO |
| `viewModelScope.launch { ... }` | เปิด coroutine ผูกอายุกับ ViewModel | background work |
| `runCatching { ... }.onSuccess { }.onFailure { }` | try/catch แบบ functional | network call |
| `@Composable fun ...` | ฟังก์ชันที่ "วาด UI" | ทุกหน้าและทุก widget |
| `remember { ... }` | จำค่าเฉพาะ recomposition นี้ | derived state ใน Composable |
| `MutableStateFlow` / `StateFlow` | observable holder (read+write / read-only) | state ใน ViewModel |
| `_state` (underscore) | convention: private mutable; expose immutable `state` | encapsulation |

### State holders เปรียบเทียบ

- **`mutableStateOf(...)`** — ใช้ใน Composable (ใน `remember { ... }`) สำหรับ local UI state
- **`MutableStateFlow(...)`** — ใช้ใน ViewModel แชร์ข้าม screens, ทำ test ได้
- รวมโดย `collectAsStateWithLifecycle()` เพื่อให้ Compose subscribe + ปลดเมื่อหน้าหายไป

## 5. Hilt DI ทำงานยังไง

มี 3 จุดที่ต้องจำ:

1. **ติดบนคลาส** เพื่อบอก Hilt ว่า "ตัวนี้มีฉีดได้":
   - `@HiltAndroidApp` บน `PaymentsApp` (root container)
   - `@AndroidEntryPoint` บน `MainActivity`
   - `@HiltViewModel` บน ViewModel
   - `@Inject constructor(...)` บน `PaymentRepository`

2. **บอกสูตรการสร้าง** ของที่ Hilt สร้างเองไม่ได้ (พวก library types):
   - `di/NetworkModule.kt` มี `@Provides` หลายตัว — Retrofit, OkHttpClient, Json, PaymentsApi
   - `@Module` + `@InstallIn(SingletonComponent::class)` = "ทุก provider นี่ singleton ทั้ง app"

3. **เรียกใช้** ใน Composable: `val vm: CheckoutViewModel = hiltViewModel()`

ลำดับเวลา: app start → `PaymentsApp` เริ่ม → Hilt เตรียม graph → MainActivity ขอ `CheckoutViewModel` → Hilt เห็นว่ามันต้องการ `PaymentRepository` → ขอ `PaymentsApi` → ขอ `Retrofit` → ขอ `OkHttpClient` + `Json` → all the way down

## 6. Navigation อ่านยังไง

`ui/navigation/AppNavGraph.kt`

```kotlin
NavHost(navController = nav, startDestination = Routes.Checkout) {
    composable(Routes.Checkout) {
        CheckoutScreen(onPaymentCreated = { paymentId -> nav.navigate(Routes.payment(paymentId)) })
    }
    composable(Routes.Payment, arguments = listOf(navArgument("paymentId") { type = NavType.StringType })) { entry ->
        val paymentId = entry.arguments?.getString("paymentId").orEmpty()
        PaymentScreen(paymentId = paymentId, onDone = { nav.popBackStack(...) })
    }
}
```

- `Routes.Payment = "payment/{paymentId}"` — เส้นทางมี path param
- `Routes.payment(id) = "payment/$id"` — helper เติม id ลง template
- `nav.navigate(...)` push หน้าใหม่ ; `nav.popBackStack(...)` ย้อนกลับ

## 7. IDE shortcut ที่ใช้บ่อย (Android Studio / IntelliJ บน Mac)

| Shortcut | ทำ |
|---|---|
| `⌘ + click` หรือ `⌘B` | กระโดดไปยัง definition |
| `⌥ + ⌘ + B` | กระโดดไปยัง implementation (interface → impl) |
| `⌘ + F12` | structure ของไฟล์นี้ (เลื่อนไปหา method) |
| `⌘ + ⌥ + L` | format file |
| `⌘ + E` | recent files |
| `⇧ + ⇧` | search everywhere (พิมพ์ชื่อ class/file/symbol) |
| `⌃ + R` | run current configuration |
| `⌘ + ⌃ + R` | run last configuration |
| `⌘ + F9` | build |
| `⌘ + ⌃ + Space` | smart code completion |
| `⌥ + Enter` | quick fix / context action |

> เปิดหน้าใดก็ตามแล้วกด `⇧⇧` พิมพ์ "CheckoutScreen" → กระโดดเข้าไฟล์ทันที

## 8. "ถ้าจะแก้ X ดูที่ Y"

| อยากทำ | ไปที่ |
|---|---|
| เปลี่ยนข้อความบนปุ่ม | `res/values/strings.xml` (+ `values-th/` ถ้าต้องการแปล) |
| เปลี่ยนสีแบรนด์ | `ui/theme/Color.kt` (และ `Theme.kt` ถ้าเอา new color เข้า scheme) |
| เปลี่ยน base URL ของ API | `app/build.gradle.kts` → `buildConfigField("API_BASE_URL", ...)` |
| เพิ่ม endpoint ใหม่ | `data/api/PaymentsApi.kt` + DTO ที่ `dto/Dtos.kt` + เรียกใน Repository |
| เพิ่มหน้าใหม่ | สร้าง `*Screen.kt` + `*ViewModel.kt` ใต้ `ui/<feature>/` แล้วเพิ่ม route ใน `AppNavGraph.kt` |
| เพิ่ม global state ข้ามหน้า | สร้าง singleton class ที่ inject ผ่าน Hilt (`@Singleton @Inject constructor`) |
| ปรับ rate ของ polling | `PaymentViewModel.POLL_INTERVAL_MS` |
| เปลี่ยน QR ขนาด | `QrEncoder.encode(payload, sizePx = ...)` |
| ตั้ง permission ใหม่ | `AndroidManifest.xml` (`<uses-permission ...>`) |

## 9. เมื่อ build พัง

| Error | สาเหตุ/วิธีแก้ |
|---|---|
| `Unresolved reference: BuildConfig` | `app/build.gradle.kts` → `buildFeatures { buildConfig = true }` |
| `Hilt_PaymentsApp` ใช้ `kapt` ไม่เจอ | เราใช้ **KSP** ไม่ใช่ KAPT (`ksp(libs.hilt.compiler)` ใน build.gradle) — เช็คว่าใช้ `ksp` ไม่ใช่ `kapt` |
| `cannot find symbol class R` | resource ผิด — ดู logcat บนสุดของ error pane จะมี XML ที่ทำ aapt fail |
| `Manifest merger failed` | conflict กับ library — `tools:replace` หรือเช็ค `:app` deps |
| Network call ค้าง | emulator → `10.0.2.2` ; real device → ต้องใส่ IP ของเครื่อง dev + อนุญาต cleartext |

## 10. รัน app

**Emulator (ทาง Android Studio):**
1. เปิด `mobile/` ใน Android Studio
2. เลือก device จาก device manager
3. กด `⌃R` (run)
4. ต้อง backend รันอยู่ที่ `localhost:3000` ก่อน (`docker compose up -d` ใน `backend/`)

**CLI:**
```bash
cd mobile
JAVA_HOME=/Library/Java/JavaVirtualMachines/zulu-17.jdk/Contents/Home \
  ./gradlew :app:installDebug
# (ต้องมี emulator หรือ device เชื่อมอยู่)
```

**Logcat filter ที่มีประโยชน์:**
- `package:mine` — เฉพาะแอปเรา
- `tag:OkHttp` — log request/response (มาจาก `HttpLoggingInterceptor`)
- `tag:PaymentsFCM` — push messages
