# VLC for Android - Architecture Documentation

## Table of Contents
- [Overview](#overview)
- [Project Information](#project-information)
- [Module Structure](#module-structure)
- [Architecture Pattern](#architecture-pattern)
- [Technology Stack](#technology-stack)
- [Core Components](#core-components)
- [Key Features](#key-features)
- [Native Integration](#native-integration)
- [Data Layer](#data-layer)
- [Build System](#build-system)
- [Customization Guide](#customization-guide)

## Overview

VLC for Android is the official Android port of VLC media player, featuring a complete media library system, extensive codec support through libVLC, and advanced features including Android TV support, remote access capabilities, and metadata lookup via Moviepedia.

**Current Version:** 3.7.0 Beta 2 (versionCode: 3060530)

**Application ID:** org.videolan.vlc

**License:** GPLv2 (or later) / GPLv3 (due to Android libraries)

## Project Information

### Version Details
- **LibVLC Version:** 3.6.5 (VLC 3.x) / 4.0.0-eap23 (VLC 4.x)
- **Medialibrary Version:** 0.13.16-rc20
- **Remote Access Version:** 0.10.0
- **Kotlin Version:** 2.1.20
- **Android Gradle Plugin:** 8.13.0

### SDK Requirements
- **Minimum SDK:** 17 (Android 4.2) for VLC 3.x, 21 (Android 5.0) for VLC 4.x
- **Target SDK:** 36
- **Compile SDK:** 36
- **Build Tools:** 36.0.0

### Supported ABIs
- ARMv7-A (armeabi-v7a)
- ARMv8-A (arm64-v8a)
- x86
- x86_64

## Module Structure

The project uses a **multi-module Gradle architecture** with clear separation of concerns:

### Core Modules

#### 1. application/vlc-android
The main library module containing core VLC functionality:
- Media playback engine integration
- UI components (Activities, Fragments, ViewModels)
- Media library providers
- Repositories for data management
- Service layer (PlaybackService, MediaParsingService)
- TV-specific components

**Key packages:**
```
org.videolan.vlc
├── gui/                    # UI components
│   ├── audio/             # Audio browsing UI
│   ├── video/             # Video browsing UI
│   ├── browser/           # File/network browsing
│   ├── dialogs/           # Dialog fragments
│   └── tv/                # Android TV UI
├── viewmodels/            # MVVM ViewModels
├── repository/            # Data repositories
├── providers/             # Medialibrary data providers
├── media/                 # Player controllers
└── util/                  # Utilities
```

#### 2. application/app
Application wrapper that assembles the final APK:
- Combines all feature modules
- Defines build variants and flavors
- APK signing configuration
- Multi-ABI split configuration

#### 3. medialibrary
JNI wrapper for native medialibrary:
- Native C++ code for media scanning
- Java/Kotlin interfaces for data access
- SQLite-based media indexing
- Thumbnail generation
- Metadata extraction

#### 4. libvlcjni:libvlc
LibVLC native library bindings (downloaded via Maven in debug/release builds)

### Feature Modules

#### 5. application/television
Android TV/Leanback implementation:
- TV-optimized UI components
- Leanback fragments and presenters
- TV recommendations service
- Remote control support
- TV Provider integration

#### 6. application/moviepedia
Movie metadata and information feature:
- Separate Room database for movie metadata
- Retrofit-based API integration
- Cast and crew information
- Poster and backdrop images
- Search functionality

#### 7. application/remote-access-server
Remote web access server (Ktor-based):
- HTTP/WebSocket server implementation
- RESTful API endpoints
- SSL/TLS support
- Session-based authentication
- Media streaming capabilities

#### 8. application/remote-access-client
Web UI assets for remote access:
- Vue.js-based web interface
- Compiled static assets
- Responsive design for mobile/desktop

#### 9. application/mediadb
Room database for app-specific data:
- External subtitles
- Audio/subtitle slaves
- Browser favorites
- Custom directories
- Widget configurations
- Equalizer presets

#### 10. application/resources
Shared resources and string translations:
- Localized strings (100+ languages)
- Common drawables
- Shared layouts
- Style definitions

#### 11. application/tools
Common utility classes:
- Extension functions
- Helper utilities
- Shared constants
- Common interfaces

#### 12. application/live-plot-graph
Real-time graphing component for audio visualization

#### 13. application/donations
In-app donations/purchase management

## Architecture Pattern

VLC Android implements **MVVM (Model-View-ViewModel)** with the following layers:

### Presentation Layer
- **Activities** - Entry points and navigation containers
- **Fragments** - Reusable UI components
- **ViewModels** - Business logic and state management
- **Data Binding** - XML-based declarative UI

### Domain Layer
- **Repositories** - Data abstraction and caching
- **Providers** - Medialibrary data source managers
- **Use Cases** - Business logic encapsulation

### Data Layer
- **Room Databases** - Local persistence (MediaDatabase, MoviePediaDatabase)
- **Medialibrary** - Native media scanning and indexing
- **Network APIs** - Remote data sources (Moviepedia, remote access)

### Key Design Patterns
- **Repository Pattern** - Data abstraction
- **Provider Pattern** - Media data sourcing
- **Observer Pattern** - LiveData/Flow for reactive updates
- **Singleton Pattern** - Database, Settings, VLCInstance
- **Delegation Pattern** - Player delegates (Orientation, Overlay, Resize)

## Technology Stack

### Core Android Libraries

#### UI Framework
```gradle
androidx.appcompat:appcompat:1.6.1
com.google.android.material:material:1.11.0
androidx.constraintlayout:constraintlayout:2.1.4
androidx.recyclerview:recyclerview:1.3.2
androidx.viewpager2:viewpager2:1.0.0
```

#### Architecture Components
```gradle
androidx.lifecycle:lifecycle-*:2.5.1
  - lifecycle-viewmodel-ktx
  - lifecycle-livedata-ktx
  - lifecycle-runtime-ktx
  - lifecycle-service
  - lifecycle-process

androidx.room:room-*:2.6.1
  - room-runtime
  - room-compiler (KSP)

androidx.paging:paging-runtime-ktx:3.2.1
```

#### Android Jetpack
```gradle
androidx.activity:activity-ktx:1.8.2
androidx.fragment:fragment-ktx:1.6.2
androidx.media:media:1.6.0
androidx.window:window:1.1.0
androidx.car.app:app:1.7.0-beta03
androidx.leanback:leanback:1.0.0
androidx.tvprovider:tvprovider:1.0.0
```

### Kotlin & Coroutines
```gradle
org.jetbrains.kotlin:kotlin-stdlib:2.1.20
org.jetbrains.kotlin:kotlin-reflect:2.1.20
org.jetbrains.kotlinx:kotlinx-coroutines-core:1.7.1
org.jetbrains.kotlinx:kotlinx-coroutines-android:1.7.1
```

### Networking
```gradle
# Remote Access Server
io.ktor:ktor-server-*:2.3.7
  - ktor-server-core
  - ktor-server-netty
  - ktor-server-websockets
  - ktor-server-auth
  - ktor-server-content-negotiation

# Moviepedia API
com.squareup.retrofit2:retrofit:2.7.1
com.squareup.moshi:moshi:1.8.0
com.squareup.okhttp3:logging-interceptor:4.2.1
```

### Security
```gradle
org.bouncycastle:bcprov-jdk18on:1.79  # TLS certificates
```

### UI Libraries
```gradle
nl.dionsegijn:konfetti-xml:2.0.4       # Celebration animations
com.google.zxing:core:3.4.0            # QR code generation
com.jaredrummler:colorpicker:1.1.0     # Color picker
androidx.palette:palette-ktx:1.0.0     # Color extraction
```

### Testing
```gradle
# Unit Testing
junit:junit:4.13.2
org.mockito:mockito-core:2.25.0
io.mockk:mockk:1.9.3
org.robolectric:robolectric:4.3.1
com.jraska.livedata:testing-ktx:1.2.0

# Instrumented Testing
androidx.test.espresso:espresso-*:3.5.1
androidx.test:core:1.5.0
androidx.test:orchestrator:1.4.2
androidx.room:room-testing:2.6.1
tools.fastlane:screengrab:2.1.0
```

### Build System
- **Gradle:** Android Gradle Plugin 8.13.0
- **KSP:** 2.1.20-1.0.32 (Kotlin Symbol Processing for annotation processing)
- **Parcelize:** Kotlin Parcelable code generation
- **KAPT:** Kotlin Annotation Processing (legacy)
- **Desugaring:** Java 8+ API support on older Android versions

## Core Components

### Playback System

#### PlaybackService
The heart of media playback, extending MediaBrowserServiceCompat:
- **Location:** `org.videolan.vlc.PlaybackService`
- **Responsibilities:**
  - Media playback lifecycle management
  - MediaSession integration for external control
  - Android Auto support
  - Notification management
  - Widget updates
  - Audio focus handling
  - Headphone/Bluetooth event handling

#### PlayerController
Media player wrapper around libVLC:
- **Location:** `org.videolan.vlc.media.PlayerController`
- **Features:**
  - Coroutine-based async operations
  - Progress tracking via LiveData
  - Video surface management
  - Subtitle/audio track handling
  - Playback speed control
  - A-B repeat functionality

#### PlaylistManager
Queue and playlist management:
- **Location:** `org.videolan.vlc.media.PlaylistManager`
- **Features:**
  - Media queue handling
  - Shuffle and repeat modes
  - Next/previous navigation
  - Playlist saving/loading

### UI Components

#### MainActivity
Main navigation hub:
- **Location:** `org.videolan.vlc.gui.MainActivity`
- **Features:**
  - Bottom navigation
  - Fragment container management
  - Media FAB (Floating Action Button)
  - Mini player integration

#### VideoPlayerActivity
Full-screen video player:
- **Location:** `org.videolan.vlc.gui.video.VideoPlayerActivity`
- **Features:**
  - Custom gesture controls
  - Orientation handling
  - Picture-in-Picture support
  - Subtitle/audio track selection
  - Playback speed controls
  - Advanced options (delay, equalizer)

#### AudioPlayerContainerActivity
Bottom sheet audio player:
- **Location:** `org.videolan.vlc.gui.AudioPlayerContainerActivity`
- **Features:**
  - Expandable bottom sheet
  - Cover art display
  - Playlist management
  - Now playing info

### ViewModels (MVVM)

#### Base ViewModels
- **MedialibraryViewModel** - Base class with medialibrary integration
- **SortableModel** - Sorting and filtering capabilities
- **DisplaySettingsViewModel** - UI preferences

#### Browser ViewModels
- **AudioBrowserViewModel** - Audio library browsing
- **VideosViewModel** - Video library management
- **PlaylistViewModel** - Playlist management
- **AlbumSongsViewModel** - Album track listing

#### TV ViewModels
Specialized ViewModels for Android TV interface

### Providers

#### Media Providers
Data providers wrapping medialibrary:
```
providers/
├── BrowserProvider          # Base provider
├── medialibrary/
│   ├── AlbumsProvider      # Albums data
│   ├── ArtistsProvider     # Artists data
│   ├── GenresProvider      # Genres data
│   ├── PlaylistsProvider   # Playlists data
│   ├── TracksProvider      # Audio tracks
│   ├── VideosProvider      # Videos data
│   ├── FoldersProvider     # Folder organization
│   └── VideoGroupsProvider # Video grouping
└── FileBrowserProvider     # File system browsing
```

### Repositories

#### Data Repositories
```
repository/
├── BrowserFavRepository      # Favorite locations
├── DirectoryRepository       # Custom directories
├── EqualizerRepository       # Audio equalizer presets
├── ExternalSubRepository     # External subtitles
├── SlaveRepository           # Audio/subtitle slaves
└── WidgetRepository          # Widget configurations
```

## Key Features

### 1. Media Library
- **Native Scanning:** C++ implementation for performance
- **SQLite Database:** Fast indexed access
- **Metadata Extraction:** Artist, album, genre, artwork
- **Thumbnail Generation:** Automatic video/audio thumbnails
- **Smart Grouping:** Folder and video grouping support

### 2. Network Browsing
- **Protocols:** SMB, SFTP, FTP, HTTP, UPnP, DLNA
- **Server Discovery:** Automatic network share discovery
- **Favorites System:** Save frequently accessed locations
- **Custom Directories:** Add external storage paths

### 3. Android TV Support
- **Leanback UI:** TV-optimized interface
- **Recommendations:** Home screen content suggestions
- **D-pad Navigation:** Remote control support
- **TV Provider:** Integration with Android TV content framework

### 4. Remote Access
- **Web Interface:** Browser-based media control
- **Ktor Server:** Embedded HTTP/WebSocket server
- **SSL/TLS:** Secure connections with self-signed certificates
- **Media Streaming:** Stream content over network
- **API Endpoints:**
  - `/api/browse` - Library browsing
  - `/api/play` - Playback control
  - `/ws` - WebSocket for real-time updates

### 5. Moviepedia
- **Metadata Lookup:** Movie and TV show information
- **Cast & Crew:** Actor and director information
- **Images:** Posters and backdrop artwork
- **Search:** Find content by title
- **Database:** Separate Room database for metadata

### 6. Widgets
- **MiniPlayerAppWidget:** Compact playback controls
- **VLCAppWidget:** Full-featured home screen widget
- **Configuration:** Customizable widget settings
- **Live Updates:** Real-time playback state sync

### 7. Audio Features
- **Equalizer:** 10-band graphic equalizer with presets
- **Audio Filters:** Bass boost, reverb, compressor
- **Playback Speed:** 0.25x to 4x speed control
- **A-B Repeat:** Loop specific sections
- **Audio Delay:** Synchronization adjustment

### 8. Video Features
- **Hardware Decoding:** GPU-accelerated playback
- **Gesture Controls:** Volume, brightness, seeking
- **Subtitle Support:** External subtitle files (.srt, .ass, etc.)
- **Picture-in-Picture:** Background video playback
- **Screenshot:** Capture video frames

### 9. Android Auto Integration
- **Car App Library:** Android Auto/Android Automotive support
- **Voice Control:** Integration with Google Assistant
- **Safe UI:** Driver-friendly interface
- **MediaSession:** Standard Android media control

## Native Integration

### LibVLC Integration

#### Distribution Strategy
- **Debug/Release Builds:** Downloaded from Maven Central
  ```gradle
  debugApi "org.videolan.android:libvlc-all:3.6.5"
  releaseApi "org.videolan.android:libvlc-all:3.6.5"
  ```
- **Dev Builds:** Compiled from source
  ```gradle
  devApi project(':libvlcjni:libvlc')
  ```

#### Native Libraries
```
lib/[abi]/
├── libvlc.so          # Core VLC engine
├── libvlcjni.so       # JNI bindings
└── libc++_shared.so   # C++ standard library
```

#### VLC Capabilities
- **Codecs:** All video/audio formats
- **Hardware Acceleration:** MediaCodec integration
- **Streaming:** RTSP, HTTP, HLS, DASH protocols
- **Subtitles:** Advanced SubStation Alpha (ASS/SSA)
- **HDR:** HDR10, HLG support with tone mapping
- **Audio Passthrough:** HDMI/SPDIF for DTS-HD, TrueHD
- **360° Video:** VR and 360° video playback
- **Chromecast:** Renderer integration

### Medialibrary Native Layer

#### JNI Architecture
```
medialibrary/
├── jni/
│   ├── AndroidMediaLibrary.cpp    # Main JNI bridge
│   ├── AndroidDeviceLister.cpp    # Storage detection
│   ├── medialibrary.cpp            # Core implementation
│   └── utils.cpp                   # Helper functions
└── src/
    └── org/videolan/medialibrary/
        └── interfaces/              # Java/Kotlin interfaces
```

#### Native Features
- **Multi-threaded Scanning:** Parallel file discovery
- **SQLite Backend:** Native database management
- **Metadata Extraction:** ffprobe integration
- **Thumbnail Generation:** Video frame extraction
- **Efficient Indexing:** Optimized database queries

#### Media Types
```
Medialibrary Tables:
├── Media            # All media files
├── Album            # Music albums
├── Artist           # Artists/composers
├── Genre            # Music genres
├── Playlist         # User playlists
├── Folder           # Folder structure
├── VideoGroup       # Video collections
└── Bookmarks        # Playback positions
```

## Data Layer

### Room Databases

#### MediaDatabase
Primary app database for user data:

**Version:** 37 (extensive migration history)

**Entities:**
```kotlin
@Entity(tableName = "external_subtitles_table")
data class ExternalSub(
    @PrimaryKey val idSubtitle: String,
    val subtitlePath: String,
    val mediaPath: String,
    val subLanguageID: String,
    val movieReleaseName: String
)

@Entity(tableName = "fav_table")
data class BrowserFav(
    @PrimaryKey val uri: Uri,
    val title: String?,
    val iconUrl: String?,
    val type: Long
)

@Entity(tableName = "CustomDirectory")
data class CustomDirectory(
    @PrimaryKey val path: String
)

@Entity(tableName = "widget_table")
data class Widget(
    @PrimaryKey val widgetId: Int,
    val width: Int,
    val height: Int,
    val theme: Int,
    val lightTheme: Boolean,
    val backgroundColor: Int,
    val foregroundColor: Int
)
```

**DAOs:**
- ExternalSubDao
- SlaveDao
- BrowserFavDao
- CustomDirectoryDao
- WidgetDao
- EqualizerDao

#### MoviePediaDatabase
Separate database for movie metadata:

**Version:** 1

**Entities:**
```kotlin
@Entity(tableName = "media_metadata")
data class MediaMetadata(
    @PrimaryKey val mlId: Long,
    val type: Int,
    val title: String,
    val summary: String?,
    val genres: String?,
    val releaseDate: String?,
    val rating: Float,
    val voteCount: Int,
    val tmdbId: String?,
    val imdbId: String?
)

@Entity(tableName = "person")
data class Person(
    @PrimaryKey val personId: String,
    val name: String,
    val image: String?
)

@Entity(tableName = "media_person_join",
        primaryKeys = ["mediaId", "personId"])
data class MediaPersonJoin(
    val mediaId: Long,
    val personId: String,
    val type: Int  // Actor, Director, etc.
)
```

### Medialibrary Native Database
SQLite database managed by native code:
- **Location:** App data directory
- **Management:** Native C++ code
- **Access:** Java/Kotlin interfaces
- **Tables:** Media, Artist, Album, Genre, Playlist, Folder, VideoGroup

### SharedPreferences
Settings management:
- **Singleton:** Settings.kt
- **Framework:** AndroidX Preferences
- **Categories:** General, Video, Audio, Subtitles, Network, TV
- **Search:** Searchable preferences

### Data Flow Architecture

#### Media Scanning Flow
```
User triggers scan
    ↓
MediaParsingService.startScan()
    ↓
Medialibrary.discover()
    ↓
Native C++ scanning (multi-threaded)
    ↓
SQLite database updated
    ↓
MediaWrapper objects created
    ↓
Providers query medialibrary
    ↓
ViewModels transform data
    ↓
LiveData/Flow emits to UI
    ↓
RecyclerView displays media
```

#### Playback Flow
```
User selects media
    ↓
ViewModel.play(media)
    ↓
PlaybackService.play()
    ↓
PlayerController.load()
    ↓
LibVLC playback starts
    ↓
MediaSession state updated
    ↓
Notifications/Widgets updated
    ↓
UI observes LiveData changes
```

## Build System

### Build Variants

#### Build Types
```gradle
buildTypes {
    debug {
        applicationIdSuffix ".debug"
        multiDexEnabled = true
    }

    release {
        minifyEnabled = false
        proguardFiles 'proguard.cfg'
    }

    signedRelease {
        initWith release
        signingConfig = signingConfigs.release
    }

    dev {
        initWith debug
        # Compiles LibVLC from source
    }

    vlcBundle {
        initWith release
        minSdk = 30  # Google Play bundle
    }

    vlcBundleAmazon {
        initWith release  # Amazon App Store
    }
}
```

#### ABI Splits
```gradle
splits {
    abi {
        enable = isReleaseBuild
        include "armeabi-v7a", "arm64-v8a", "x86", "x86_64"
    }
}
```

#### Version Code Scheme
Format: `T M NN RR AA`
- **T:** Target (1 = Android)
- **M:** Major version (0-9)
- **NN:** Minor version (00-99)
- **RR:** Revision (00-99)
- **AA:** ABI code (0-9)

Example: 3060530
- 3 = Android
- 06 = Major version 6
- 05 = Minor version 5
- 30 = Revision 30

### Compilation Process

#### Application Build
```bash
# Debug build (downloads LibVLC from Maven)
./gradlew assembleDebug

# Release build
./gradlew assembleRelease

# Signed release build
./gradlew assembleSignedRelease

# Dev build (requires LibVLC source)
./gradlew assembleDev
```

#### LibVLC Build (from source)
```bash
# Setup environment
export ANDROID_SDK=/path/to/android-sdk
export ANDROID_NDK=/path/to/android-ndk

# Build LibVLC for specific ABI
buildsystem/compile.sh -l -a arm64

# Build for all ABIs
buildsystem/compile.sh -l -a all

# Release build
buildsystem/compile.sh -l -r -a arm64
```

#### Medialibrary Build
```bash
buildsystem/compile.sh -ml -a arm64
```

### Gradle Configuration

#### Project-level (build.gradle)
```gradle
buildscript {
    ext {
        android_plugin_version = '8.13.0'
        kotlin_version = '2.1.20'
        kotlinx_version = '1.7.1'
    }
}

plugins {
    id 'com.google.devtools.ksp' version '2.1.20-1.0.32' apply false
}
```

#### Module-level Features
```gradle
plugins {
    id 'com.android.library'
    id 'org.jetbrains.kotlin.android'
    id 'kotlin-kapt'                # Kotlin annotation processing
    id 'com.google.devtools.ksp'    # Kotlin Symbol Processing
    id 'kotlin-parcelize'           # Parcelable generation
}

android {
    dataBinding {
        enabled = true               # Data binding
    }

    buildFeatures {
        renderScript = true          # RenderScript support
        aidl = true                  # AIDL support
        buildConfig = true           # BuildConfig generation
    }
}
```

## Customization Guide

### For Personal Use Customization

#### 1. Change Application ID
**File:** `build.gradle` (root)
```gradle
ext {
    appId = "com.yourcompany.yourplayer"  // Change this
}
```

#### 2. Modify Branding
**Files to change:**
- `application/resources/res/values/strings.xml` - App name
- `application/app/src/main/res/mipmap-*/` - App icons
- `application/resources/res/drawable/` - Splash screen, logos

#### 3. Remove Unwanted Features

**Remove TV Support:**
```gradle
// In application/app/build.gradle
dependencies {
    // Comment out:
    // implementation project(':application:television')
}
```

**Remove Remote Access:**
```gradle
dependencies {
    // Comment out:
    // implementation project(':application:remote-access-server')
}
```

**Remove Moviepedia:**
```gradle
// In application/vlc-android/build.gradle
// Remove moviepedia dependencies and related code
```

#### 4. Add Custom Features

**Example: Add custom codec priority:**

**File:** Create `org/videolan/vlc/custom/CodecPriority.kt`
```kotlin
object CodecPriority {
    fun configurePlayer(player: IVLCVout) {
        // Custom codec configuration
        player.setVideoTrack(-1)  // Disable video
        player.setAudioTrack(0)    // Force first audio track
    }
}
```

**Integrate in PlayerController:**
```kotlin
// In PlayerController.kt
import org.videolan.vlc.custom.CodecPriority

override fun play() {
    super.play()
    CodecPriority.configurePlayer(vout)
}
```

#### 5. Customize UI Theme

**File:** `application/resources/res/values/styles.xml`
```xml
<style name="Theme.VLC.Custom" parent="Theme.VLC">
    <item name="colorPrimary">@color/your_primary_color</item>
    <item name="colorPrimaryDark">@color/your_primary_dark_color</item>
    <item name="colorAccent">@color/your_accent_color</item>
</style>
```

**Apply in AndroidManifest.xml:**
```xml
<application
    android:theme="@style/Theme.VLC.Custom">
```

#### 6. Add Custom Settings

**File:** `application/vlc-android/res/xml/preferences.xml`
```xml
<PreferenceScreen>
    <PreferenceCategory android:title="Custom Settings">
        <SwitchPreference
            android:key="custom_feature_enabled"
            android:title="Enable Custom Feature"
            android:defaultValue="false" />
    </PreferenceCategory>
</PreferenceScreen>
```

**Access in code:**
```kotlin
val enabled = Settings.getInstance(context)
    .getBoolean("custom_feature_enabled", false)
```

#### 7. Modify Network Protocols

**File:** `org/videolan/vlc/util/BrowserProvider.kt`
```kotlin
override fun browseRoot(): List<MediaWrapper> {
    val list = mutableListOf<MediaWrapper>()

    // Add custom protocol
    list.add(MediaWrapper("custom://myserver").apply {
        type = MediaWrapper.TYPE_DIR
        title = "My Custom Server"
    })

    return list
}
```

#### 8. Custom Video Player Controls

**File:** Create custom overlay fragment:
```kotlin
class CustomPlayerOverlay : Fragment() {
    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        // Custom control layout
        return inflater.inflate(R.layout.custom_player_overlay, container, false)
    }
}
```

**Integrate in VideoPlayerActivity:**
```kotlin
// Replace default overlay with custom one
supportFragmentManager.beginTransaction()
    .replace(R.id.player_overlay_container, CustomPlayerOverlay())
    .commit()
```

#### 9. Add Analytics/Tracking

**File:** Create `Analytics.kt`
```kotlin
object Analytics {
    fun trackEvent(category: String, action: String) {
        // Your analytics implementation
        // e.g., Firebase, Mixpanel, custom backend
    }

    fun trackPlayback(media: MediaWrapper) {
        trackEvent("Playback", "Play: ${media.title}")
    }
}
```

**Integrate in PlaybackService:**
```kotlin
override fun play(media: MediaWrapper) {
    Analytics.trackPlayback(media)
    super.play(media)
}
```

#### 10. Custom Storage Locations

**File:** Modify `DirectoryRepository.kt`
```kotlin
fun addCustomLocations() {
    // Add custom default directories
    val customLocations = listOf(
        "/storage/custom/Movies",
        "/storage/custom/Music"
    )

    customLocations.forEach { path ->
        addCustomDirectory(path)
    }
}
```

### Build Configuration for Custom Version

#### 1. Setup signing configuration

**File:** `gradle.properties` (create in project root)
```properties
keyStoreFile=/path/to/your/keystore.jks
storealias=your_key_alias
storepwd=your_keystore_password
```

#### 2. Build custom APK
```bash
# Build signed release
./gradlew assembleSignedRelease

# Output location:
# application/app/build/outputs/apk/signedRelease/
```

#### 3. Test custom build
```bash
# Install on device
adb install -r application/app/build/outputs/apk/signedRelease/YourApp.apk

# Check logs
adb logcat | grep VLC
```

### Code Organization Best Practices

#### 1. Keep custom code separate
```
application/vlc-android/src/
└── org/videolan/vlc/
    └── custom/              # Your custom code here
        ├── features/
        ├── ui/
        └── utils/
```

#### 2. Use feature flags
```kotlin
object Features {
    const val CUSTOM_FEATURE_1 = true
    const val CUSTOM_FEATURE_2 = false
    const val ENABLE_ANALYTICS = true
}
```

#### 3. Document changes
Create `CUSTOM_CHANGES.md` documenting all modifications for future reference.

### Common Customization Scenarios

#### Scenario 1: Corporate/Enterprise Deployment
- Remove donations module
- Add corporate branding
- Implement SSO authentication
- Add network policy enforcement
- Custom streaming sources

#### Scenario 2: Educational Use
- Simplified UI for students
- Restricted network access
- Pre-configured media sources
- Usage analytics for teachers
- Parental controls

#### Scenario 3: Specialized Media Player
- Support only specific formats
- Custom video filters
- Integration with specific hardware
- Custom subtitle rendering
- Specialized audio processing

## Additional Resources

### Official Documentation
- **Main Website:** https://www.videolan.org/vlc/
- **Wiki:** https://wiki.videolan.org/
- **Android Compile Guide:** https://wiki.videolan.org/AndroidCompile/
- **LibVLC Docs:** https://code.videolan.org/videolan/libvlc-android-samples

### Source Code
- **GitLab:** https://code.videolan.org/videolan/vlc-android
- **Issues:** https://code.videolan.org/videolan/vlc-android/issues
- **LibVLC Maven:** https://search.maven.org/artifact/org.videolan.android/libvlc-all

### Community
- **Mailing List:** android@videolan.org
- **IRC:** #videolan on libera.chat
- **Forum:** https://forum.videolan.org/viewforum.php?f=35
- **Transifex:** https://www.transifex.com/yaron/vlc-trans/

### Development Tools
- **Android Studio:** Latest stable version
- **Android SDK:** API 36
- **Android NDK:** r26d or later
- **Git:** For version control
- **Python:** For build scripts

## Conclusion

VLC for Android is a comprehensive, production-grade media player with:

- **Modern Architecture:** MVVM with clean separation of concerns
- **Kotlin-First:** Leveraging coroutines and modern language features
- **Modular Design:** 13 distinct modules for maintainability
- **Native Performance:** C++ integration for critical operations
- **Extensive Features:** TV support, remote access, metadata lookup
- **Platform Integration:** Auto, TV, widgets, MediaSession
- **Customizable:** Well-structured for modifications

The architecture supports customization while maintaining code quality and performance. Whether building a personal player or enterprise solution, the modular structure allows selective feature inclusion and easy extension.
