# BharatDrive Architecture Documentation

## Overview

BharatDrive follows **MVVM (Model-View-ViewModel)** architecture combined with **Clean Architecture** principles for maintainability, testability, and scalability.

## Architecture Layers

```
┌─────────────────────────────────────┐
│      Presentation Layer (UI)        │ ← Compose Screens, ViewModels
│  (Jetpack Compose + Navigation)     │
└────────────────────┬────────────────┘
                     │
┌────────────────────▼────────────────┐
│      Domain Layer (Business Logic)  │ ← Use Cases, Repositories (Interfaces)
│     (Entities, Use Cases)           │
└────────────────────┬────────────────┘
                     │
┌────────────────────▼────────────────┐
│      Data Layer (Data Access)       │ ← Repositories (Impl), API, Database
│  (Retrofit, Room, SharedPreferences)│
└─────────────────────────────────────┘
```

## Module Structure

### App Module (:app)
- **Entry Point:** `MainActivity.kt`, `BharatDriveApplication.kt`
- **Responsibilities:**
  - Hilt DI setup
  - Navigation orchestration
  - Theme and global styling
  - Push notification handling

### Feature Modules (:feature:*)

#### :feature:auth
- Phone OTP authentication
- KYC document verification
- Face liveness detection
- User registration

```
auth/
├── data/
│   ├── AuthRepository (implementation)
│   ├── AuthService (API interface)
│   └── AuthDao (Room access)
├── domain/
│   ├── AuthRepository (interface)
│   ├── User (entity)
│   └── AuthUseCase
└── presentation/
    ├── LoginScreen
    ├── OtpScreen
    └── AuthViewModel
```

#### :feature:home
- Vehicle search by location
- Filter and sorting
- Featured vehicles
- Recent searches cache

#### :feature:booking
- Multi-step booking flow
- Date/time picker
- Add-ons selection
- Price calculation

#### :feature:payment
- UPI integration (Razorpay)
- Card payments
- Wallet management
- Payment verification

#### :feature:tracking
- Real-time GPS location tracking
- Live map display
- ETA calculation
- Emergency SOS

#### :feature:profile
- User profile management
- KYC status tracking
- Booking history
- Referral codes

### Core Modules (:core:*)

#### :core:network
- Retrofit setup
- OkHttp interceptors
- API response handling
- Error mapping

```
network/
├── di/NetworkModule.kt       ← Provides Retrofit, OkHttpClient
├── interceptor/
│   ├── AuthInterceptor
│   ├── ErrorInterceptor
│   └── LoggingInterceptor
└── model/ApiResponse.kt      ← Shared API response wrapper
```

#### :core:database
- Room database setup
- DAOs (Data Access Objects)
- Database entities
- Migration strategies

```
database/
├── BharatDriveDatabase.kt
├── dao/
│   ├── UserDao
│   ├── BookingDao
│   └── VehicleDao
└── entity/
    ├── UserEntity
    ├── BookingEntity
    └── VehicleEntity
```

#### :core:ui
- Reusable Compose components
- Design system tokens
- Common UI patterns

```
ui/
├── components/
│   ├── PrimaryButton
│   ├── VehicleCard
│   ├── BookingCard
│   └── ErrorDialog
├── theme/
│   ├── Color.kt
│   ├── Typography.kt
│   └── Theme.kt
└── utils/
    ├── Modifier extensions
    └── Compose utilities
```

#### :core:utils
- Extension functions
- Validators
- Formatters
- Common helpers

## Data Flow

### Example: Search Vehicles

```
User Input (Location, Filters)
            ↓
    SearchScreen (UI)
            ↓
    HomeViewModel.searchVehicles()
            ↓
    GetVehiclesUseCase (Domain)
            ↓
    VehicleRepository (Data)
            ↓
    ┌─────────────────────┐
    │  API Call or        │
    │  Local Cache        │
    └─────────────────────┘
            ↓
    Room Database / Retrofit API
            ↓
    Flow<List<Vehicle>> (emits data)
            ↓
    ViewModel collects & updates StateFlow
            ↓
    UI recomposes with new data
```

## MVVM Pattern

### ViewModel
```kotlin
@HiltViewModel
class HomeViewModel @Inject constructor(
    private val getVehiclesUseCase: GetVehiclesUseCase
) : ViewModel() {

    private val _vehicleState = MutableStateFlow<UiState<List<Vehicle>>>(UiState.Loading)
    val vehicleState: StateFlow<UiState<List<Vehicle>>> = _vehicleState

    fun searchVehicles(latitude: Double, longitude: Double) {
        viewModelScope.launch {
            try {
                _vehicleState.value = UiState.Loading
                val vehicles = getVehiclesUseCase(latitude, longitude)
                _vehicleState.value = UiState.Success(vehicles)
            } catch (e: Exception) {
                _vehicleState.value = UiState.Error(e.message ?: "Unknown error")
            }
        }
    }
}
```

### Composable Screen
```kotlin
@Composable
fun HomeScreen(
    viewModel: HomeViewModel = hiltViewModel()
) {
    val vehicleState by viewModel.vehicleState.collectAsStateWithLifecycle()

    when (vehicleState) {
        is UiState.Loading -> LoadingScreen()
        is UiState.Success -> VehicleList(vehicles = vehicleState.data)
        is UiState.Error -> ErrorDialog(message = vehicleState.message)
    }
}
```

## Dependency Injection with Hilt

### AppModule (app-level)
```kotlin
@Module
@InstallIn(SingletonComponent::class)
object AppModule {
    @Provides
    @Singleton
    fun provideOkHttpClient(): OkHttpClient { ... }

    @Provides
    @Singleton
    fun provideRetrofit(okHttp: OkHttpClient): Retrofit { ... }

    @Provides
    @Singleton
    fun provideBharatDriveApiService(retrofit: Retrofit): BharatDriveApiService { ... }
}
```

### Feature-level Modules
```kotlin
@Module
@InstallIn(SingletonComponent::class)
object AuthModule {
    @Provides
    @Singleton
    fun provideAuthRepository(
        api: BharatDriveApiService,
        db: BharatDriveDatabase
    ): AuthRepository = AuthRepositoryImpl(api, db)
}
```

## Data State Management

### UiState Sealed Class
```kotlin
sealed class UiState<out T> {
    object Loading : UiState<Nothing>()
    data class Success<T>(val data: T) : UiState<T>()
    data class Error(val message: String) : UiState<Nothing>()
}
```

### StateFlow Pattern
```kotlin
// ViewModel exposes immutable StateFlow
private val _state = MutableStateFlow<UiState<Data>>(UiState.Loading)
val state: StateFlow<UiState<Data>> = _state.asStateFlow()

// UI collects and renders
val state by viewModel.state.collectAsStateWithLifecycle()
```

## Error Handling

### API Error Mapping
```kotlin
suspend fun <T> safeApiCall(
    apiCall: suspend () -> ApiResponse<T>
): Result<T> {
    return try {
        val response = apiCall()
        when {
            response.status == "success" -> Result.Success(response.data!!)
            else -> Result.Error(response.error ?: "Unknown error")
        }
    } catch (e: Exception) {
        Result.Error(e.message ?: "Network error")
    }
}
```

## Testing Strategy

### Unit Tests (70% coverage target)
- Repository implementations
- ViewModels
- Use cases
- Utility functions

```kotlin
class SearchVehiclesUseCaseTest {
    @Test
    fun searchVehicles_withValidLocation_returnsVehicles() = runTest {
        // Arrange
        val result = useCase(latitude = 28.7041, longitude = 77.1025)

        // Assert
        assertTrue(result.isSuccess)
        assertEquals(expectedVehicles, result.getOrNull())
    }
}
```

### Instrumented Tests
- UI screens (Compose testing)
- Database access
- API integration

```kotlin
@RunWith(AndroidJUnit4::class)
class HomeScreenTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun homeScreen_displaysVehicleList() {
        composeTestRule.setContent {
            HomeScreen()
        }

        composeTestRule.onNodeWithText("Available Vehicles").assertExists()
    }
}
```

## Performance Optimization

### 1. Lazy Loading
```kotlin
LazyColumn {
    items(vehicles, key = { it.id }) { vehicle ->
        VehicleCard(vehicle)
    }
}
```

### 2. Image Caching with Coil
```kotlin
AsyncImage(
    model = ImageRequest.Builder(LocalContext.current)
        .data(vehicleImageUrl)
        .crossfade(true)
        .build(),
    contentDescription = "Vehicle"
)
```

### 3. Database Caching
- Cache search results in Room
- Sync on background with WorkManager
- Serve from DB first, update in background

### 4. Coroutines & Flow
```kotlin
val vehicles: Flow<List<Vehicle>> = vehicleDao.getAllVehicles()
    .map { entities -> entities.toDomainModels() }
    .flowOn(Dispatchers.IO)
```

## Offline-First Architecture

### Strategy
1. Store essential data in Room DB
2. Serve from DB first
3. Fetch fresh data from API in background
4. Update UI when new data arrives
5. Gracefully handle network errors

### Implementation
```kotlin
fun searchVehicles(lat: Double, lng: Double): Flow<List<Vehicle>> {
    return vehicleDao.getNearbyVehicles(lat, lng)
        .onEach { cachedVehicles ->
            // Fetch fresh data in background
            try {
                val freshVehicles = api.searchVehicles(lat, lng)
                vehicleDao.insertVehicles(freshVehicles)
            } catch (e: Exception) {
                // Continue serving cached data
            }
        }
}
```

## Navigation Architecture

### Jetpack Navigation Component
```
NavGraph
├── auth_navigation
│   ├── login_screen
│   ├── otp_screen
│   └── kyc_screen
├── home_navigation
│   ├── home_screen
│   ├── search_results
│   └── vehicle_detail
├── booking_navigation
│   ├── booking_flow
│   ├── payment_screen
│   └── confirmation
├── tracking_navigation
│   └── live_tracking_screen
└── profile_navigation
    └── profile_screen
```

### Deep Linking
```xml
<nav-graph>
    <activity android:name=".MainActivity">
        <intent-filter>
            <action android:name="android.intent.action.VIEW" />
            <data android:scheme="bharatdrive" android:host="vehicles" />
        </intent-filter>
    </activity>
</nav-graph>
```

## Security Architecture

### Authentication Flow
```
User → OTP via Firebase Auth → Verified → JWT Token → Stored in Keystore
```

### Data Protection
```
Sensitive Data (tokens, KYC) → EncryptedSharedPreferences → AES-256 encrypted
```

### API Security
```
Request → Certificate Pinning → HTTPS only → Interceptor adds JWT token
```

## Continuous Integration & Deployment

### Build Variants
- **Debug:** Debuggable, logging enabled, mock servers optional
- **Release:** ProGuard enabled, crash reporting active, optimized

### Testing Gates
```
Code → Lint → Detekt → Unit Tests (70% coverage) → Instrumented Tests → Build
```

## Future Scalability

### Microfeature Modules
As the app grows, each feature module can become independent:
- Separate feature teams
- Independent versioning
- Isolated testing

### Repository Pattern Evolution
```
API Repository → Cache Repository → Offline Repository → Sync Repository
```

### Remote Configuration
Using Firebase Remote Config for feature flags and A/B testing

---

**Last Updated:** May 2026  
**Maintainer:** BharatDrive Engineering Team
