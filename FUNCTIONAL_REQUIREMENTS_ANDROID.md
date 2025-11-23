# ECU Log Analysis Tool - Android Application Functional Requirements

This document outlines all functional requirements for the ECU Log Analysis Tool Android application with their acceptance criteria, implementation details, and framework decisions.

---

## Framework and Technology Stack

### Core Framework
- **Android SDK**: Native Android application framework
  - **Minimum SDK Version**: API 33 (Android 13)
  - **Target SDK Version**: API 35 (Android 15)
  - **Kotlin**: Primary programming language (recommended) or Java
  - **Material Design 3**: UI component library for modern Android design
  - **Activity/Fragment Architecture**: Standard Android navigation patterns

### Dependencies
- **MPAndroidChart v3.1.0+**: Native Android charting library for data visualization
  - Touch gesture support for zoom and pan
  - Optimized for mobile performance
- **CSV Parser**: Custom CSV parsing implementation or lightweight library
  - Streaming support for large files
  - Memory-efficient processing
- **AndroidX Libraries**:
  - `androidx.appcompat:appcompat` - Backward compatibility
  - `androidx.recyclerview:recyclerview` - Efficient list rendering
  - `androidx.lifecycle:lifecycle-viewmodel` - ViewModel for data management
  - `androidx.lifecycle:lifecycle-livedata` - Observable data holders
  - `androidx.navigation:navigation-fragment` - Navigation between tabs/views
  - `androidx.work:work-runtime` - Background processing for large files

### Build Configuration
- **Platform Support**: Android 13+ (API 33+)
- **Package Name**: `com.eculoganalysis.tool`
- **Application Name**: "ECU Log Analysis Tool"
- **Screen Support**: 
  - Phone: Optimized for 4.5" to 6.7" screens
  - Tablet: Responsive layout for 7" to 12" screens
  - Orientation: Portrait (primary), Landscape (supported)
- **Permissions Required**:
  - `READ_MEDIA_FILES` - File access (required for Android 13+)
  - `INTERNET` (optional) - For future cloud sync features

---

## Architecture Overview

### Application Structure
```
ECULogAnalysisToolAndroid/
├── app/
│   ├── src/main/java/com/eculoganalysis/tool/
│   │   ├── MainActivity.kt              # Main activity with bottom navigation
│   │   ├── FileSelectionActivity.kt     # File picker activity
│   │   ├── analysis/                    # Analysis engine modules
│   │   │   ├── DataProcessor.kt         # CSV parsing and data processing
│   │   │   ├── KnockDetector.kt         # Knock event detection logic
│   │   │   ├── BoostControlAnalyzer.kt  # Boost control analysis logic
│   │   │   ├── AFRAnalyzer.kt           # Air/Fuel ratio analysis logic
│   │   │   ├── FuelTrimAnalyzer.kt      # Short term fuel trim analysis logic
│   │   │   └── LongTermFuelTrimAnalyzer.kt # Long term fuel trim analysis logic
│   │   ├── ui/                          # UI layer
│   │   │   ├── fragments/               # Fragment modules for each tab
│   │   │   │   ├── KnockAnalysisFragment.kt
│   │   │   │   ├── BoostControlFragment.kt
│   │   │   │   ├── AFRAnalysisFragment.kt
│   │   │   │   ├── FuelTrimFragment.kt
│   │   │   │   └── LongTermFuelTrimFragment.kt
│   │   │   ├── adapters/                # RecyclerView adapters
│   │   │   │   └── EventTableAdapter.kt
│   │   │   ├── viewmodels/              # ViewModels for data management
│   │   │   │   ├── AnalysisViewModel.kt
│   │   │   │   └── TabViewModel.kt
│   │   │   └── charts/                  # Chart configuration utilities
│   │   │       └── ChartHelper.kt
│   │   └── utils/                       # Utility classes
│   │       ├── FileUtils.kt
│   │       └── FormatUtils.kt
│   └── src/main/res/
│       ├── layout/                      # XML layout files
│       ├── values/                      # Strings, colors, dimensions
│       └── drawable/                    # Icons and graphics
└── build.gradle                         # Build configuration
```

### Design Patterns
- **MVVM Architecture**: ViewModels manage UI-related data, survive configuration changes
- **Fragment-based Navigation**: Each analysis type is a Fragment with bottom navigation tabs
- **Separation of Concerns**: Analysis logic separated from UI rendering
- **Caching Strategy**: Analysis results cached in ViewModels to avoid re-computation
- **LiveData/Observable**: Reactive data updates for UI components
- **Progressive Data Processing**: Large files processed in background with WorkManager
- **Material Design Components**: Bottom navigation, cards, chips, dialogs

### Data Flow
1. User selects CSV file → Android file picker (Storage Access Framework)
2. File content read via ContentResolver → DataProcessor parses CSV in background
3. Parsed data stored in DataProcessor instance (ViewModel)
4. Analyzers (KnockDetector, BoostControlAnalyzer, AFRAnalyzer, FuelTrimAnalyzer, LongTermFuelTrimAnalyzer) process data
5. Results cached in ViewModel/Repository
6. Active Fragment observes LiveData and renders charts, statistics, and RecyclerView tables
7. User interactions (touch zoom, filter, sort) update UI without re-analysis

---

## **FR1: File Loading and Import**
**Description:** The application must allow users to load ECU log CSV files through Android's file picker interface.

**Implementation Details:**
- **File Picker**: Uses Android Storage Access Framework (SAF) with `Intent.ACTION_OPEN_DOCUMENT`
  - MIME type filter: `"text/csv"` or `"*/*"` with file extension check
  - Allows access to files from cloud storage (Google Drive, Dropbox, etc.)
  - Uses `ActivityResultLauncher` for modern Android file selection
- **File Reading**: 
  - Reads file via `ContentResolver.openInputStream()` for SAF files
  - Handles both SAF URIs and file paths
  - Asynchronous reading using `CoroutineScope` or `AsyncTask` (deprecated)
  - UTF-8 encoding with proper error handling
- **File Validation**: 
  - Checks file extension (`.csv`) or MIME type
  - Validates file size (warn if > 50MB, allow up to 100MB)
  - Shows file size and name before processing
- **Error Handling**: 
  - Try-catch blocks with user-friendly Snackbar/Toast messages
  - Handles permission denials gracefully
  - Shows progress dialog during file reading
- **UI Components**:
  - Floating Action Button (FAB) or prominent button in toolbar for "Open Log File"
  - Empty state screen with illustration when no file loaded
  - File name displayed in toolbar/subtitle after successful loading

**Acceptance Criteria:**
- User can open a CSV file via "Open Log File" button (FAB or toolbar)
- Android file picker opens with CSV filter applied
- User can select files from device storage, Google Drive, or other cloud providers
- Only CSV files are accepted (validated by extension or MIME type)
- File name is displayed in app bar/subtitle after successful loading
- Error messages are shown via Snackbar for invalid files or read failures
- Permission requests handled gracefully (Android 13+ scoped storage)
- File reading happens asynchronously without blocking UI
- Progress indicator shown during file reading for large files

---

## **FR2: CSV File Parsing**
**Description:** The application must parse ECU log CSV files with progress tracking in a background thread.

**Implementation Details:**
- **Parser Implementation**: Custom CSV parser or lightweight library (e.g., `opencsv` or custom implementation)
  - Streaming parser to handle large files efficiently
  - Processes file in chunks to avoid memory issues
- **Parsing Configuration**:
  - First row treated as column headers
  - Empty rows automatically skipped
  - Automatic type conversion for numbers (String to Double/Float)
  - Processes rows incrementally for progress tracking
- **Background Processing**: 
  - Uses `CoroutineScope` with `Dispatchers.IO` for file I/O
  - Or `WorkManager` for very large files (> 10MB)
  - Progress updates posted to main thread via `LiveData` or `Flow`
- **Progress Tracking**: 
  - Calculates progress based on bytes read or row count
  - Progress updates throttled (every 50 rows or 0.5% change)
  - Progress mapped from 10-40% of total file processing
  - Updates shown in `ProgressDialog` or `ProgressBar` in UI
- **Data Processing**:
  - 27 numeric columns explicitly converted (Time, RPM, Throttle, Knock Retard, AFR, Load, Boost, etc.)
  - Missing/null values default to 0
  - Invalid time values cause row to be filtered out
  - Data stored in `ArrayList<Map<String, Any>>` or custom data class
- **Column Detection**: 
  - Extracts columns from header row
  - Case-insensitive column name matching
  - Handles various column name formats and encoding issues
- **Performance**: 
  - Accumulates data in `ArrayList` during parsing
  - Final data stored in `DataProcessor.data` (List or Array)
  - Processes large files without blocking UI thread
  - Memory-efficient: processes in chunks, avoids loading entire file
- **Progress Fallback**: 
  - If file size unknown, estimates progress based on row count
  - Fallback progress calculation: `(rowCount * 100) / estimatedTotalRows`
  - Progress updates throttled to prevent UI blocking
- **DataProcessor Utility Methods**:
  - `getData()`: Returns parsed data list
  - `getColumns()`: Returns column names list
  - `getColumnIndex(columnName)`: Returns index of column in columns list
  - `getTimeRange()`: Returns `Pair<Double, Double>` time range from data
  - `getValueAtTime(time, columnName)`: Finds closest time match and returns value
  - Methods available for analyzers and Fragment modules to access processed data

**Acceptance Criteria:**
- Parses CSV files with headers correctly
- Handles numeric columns (Time, RPM, Throttle, Knock Retard, AFR, etc.)
- Progress dialog/bar shows parsing progress (0-100%)
- Skips empty lines during parsing
- Filters out rows with invalid time values
- Handles various column name formats (case-insensitive matching)
- Processes files with 10,000+ rows without freezing UI
- Parsing happens in background thread (doesn't block main thread)
- Memory-efficient: handles large files without OutOfMemoryError
- Progress updates visible to user during parsing

---

## **FR3: Knock Event Detection**
**Description:** The application must detect and categorize knock events from knock retard values.

**Implementation Details:**
- **Detection Algorithm**: `KnockDetector` class in `analysis/knockDetector.js`
- **Knock Threshold**: `KNOCK_THRESHOLD = -0.0001°` (any negative value indicates knock)
- **Column Matching**: 
  - Primary: "Knock Retard (°)"
  - Alternatives: "Knock Retard (deg)", "Knock Retard", "Knock Retard (degrees)"
  - Case-insensitive fallback search for columns containing "knock" and "retard"
- **Severity Classification**:
  - `severeThreshold = -4.0°` (stored in `severityThresholds.severe`)
  - Severe: `knockRetard < -4.0°`
  - Mild: `knockRetard >= -4.0° && knockRetard < -0.0001°`
- **Event Grouping**:
  - `groupingTimeWindow = 0.1` seconds (100ms)
  - Events within time window merged into single grouped event
  - Most severe knock value (most negative) preserved in grouped event
  - Averages calculated for other parameters (RPM, throttle, load, AFR, etc.)
- **Event Data Structure**:
  ```javascript
  {
    index: number,
    time: number,
    knockRetard: number,
    rpm: number,
    throttle: number,
    load: number,
    afr: number,
    boost: number,
    coolantTemp: number,
    intakeTemp: number,
    severity: 'mild' | 'severe',
    duration?: number,  // For grouped events
    eventCount?: number // Number of data points in group
  }
  ```
- **Grouping Algorithm**: 
  - Sorts events by time
  - Groups consecutive events within 0.1s window
  - Creates aggregated event with most severe knock and averaged parameters

**Acceptance Criteria:**
- Detects knock events when knock retard < -0.0001°
- Categorizes severity:
  - Severe: knock retard < -4.0°
  - Mild: knock retard ≥ -4.0° and < -0.0001°
- Groups events within 0.1 seconds (100ms) into single events
- Captures associated parameters (RPM, throttle, load, AFR, boost, temperatures)
- Handles multiple column name variations for knock retard
- Stores most severe knock value for grouped events

---

## **FR4: Summary Statistics Display**
**Description:** The application must calculate and display summary statistics for knock events.

**Acceptance Criteria:**
- Displays total knock events count
- Displays maximum knock retard (absolute value, in degrees)
- Displays percentage of time with knock events
- Displays count of severe events
- Statistics update after file processing
- Values are properly formatted (e.g., 2 decimal places for degrees, percentage format)

---

## **FR5: Chart Visualization**
**Description:** The application must display multiple interactive charts for data analysis optimized for mobile screens.

**Implementation Details:**
- **Chart Library**: MPAndroidChart v3.1.0+ (native Android charting library)
- **Chart Type**: Line charts with multiple datasets per chart
- **Chart Configuration**:
  - Charts fill available width, height adjustable (minimum 200dp)
  - Touch gestures enabled for zoom and pan
  - Legend positioned at bottom (compact for mobile)
  - Grid lines visible but subtle for readability
  - X-axis labels rotated or abbreviated for space efficiency
- **Knock Retard Chart**:
  - Dataset 1: Continuous line of all knock retard values (red, `#DC3545`)
  - Dataset 2: Severe events as scatter points (red, larger size)
  - Dataset 3: Mild events as scatter points (yellow, `#FFC107`, smaller size)
  - Knock retard values converted to absolute values for display (negative values shown as positive)
  - Line width: 2dp for main line, 4dp for event markers
- **RPM vs Knock Chart**:
  - Dataset 1: RPM line (green, `#28A745`)
  - Dataset 2: Knock events as scatter points (red, `#DC3545`)
- **Throttle vs Knock Chart**:
  - Dataset 1: Throttle line (blue, `#007BFF`)
  - Dataset 2: Knock events as scatter points (red, `#DC3545`)
- **AFR vs Knock Chart**:
  - Dataset 1: AFR line (yellow, `#FFC107`)
  - Dataset 2: Knock events as scatter points (red, `#DC3545`)
- **Event Point Mapping**:
  - Events mapped to closest time index in data list
  - Uses binary search for efficiency with sorted time data
  - Separate scatter datasets for event markers
- **Mobile Optimizations**:
  - Charts scrollable horizontally when zoomed
  - Vertical scrolling for multiple charts in tab
  - Touch targets minimum 44dp x 44dp
  - Chart height: 250-300dp (adjustable based on screen size)
  - Responsive to orientation changes
- **Performance**: 
  - Charts use data sampling for very large datasets (> 10,000 points)
  - Chart instances stored in Fragment ViewModel
  - Original time ranges cached for zoom reset
  - Memory-efficient: only active chart fully rendered

**Acceptance Criteria:**
- **Knock Retard Over Time Chart:**
  - Line chart showing knock retard over time
  - Severe events marked with red points
  - Mild events marked with yellow points
  - Continuous line for all knock retard values
- **Engine Speed vs Knock Events Chart:**
  - RPM line over time
  - Knock events overlaid as red points
- **Throttle Position vs Knock Events Chart:**
  - Throttle position line over time
  - Knock events overlaid as red points
- **Air/Fuel Ratio During Knock Events Chart:**
  - AFR line over time
  - Knock events overlaid as red points
- All charts use time (seconds) as X-axis
- Charts render without errors for large datasets
- Charts are responsive to screen size and orientation
- Charts optimized for touch interaction
- Charts scrollable when zoomed in

---

## **FR6: Chart Interaction (Zoom and Pan)**
**Description:** The application must enable touch-based zoom and pan functionality with synchronized views.

**Implementation Details:**
- **Touch Gestures**: MPAndroidChart native touch support
- **Zoom Configuration**:
  - Pinch-to-zoom: Enabled by default (two-finger pinch gesture)
  - Double-tap zoom: Enabled (zooms to 2x, double-tap again to reset)
  - Drag-to-zoom: Optional (long-press and drag to select range)
  - Mode: Horizontal (X-axis) zoom only
  - Zoom limits: Minimum 1 second range, maximum full range
- **Pan Configuration**:
  - Single-finger drag: Enabled for panning when zoomed
  - Mode: Horizontal (X-axis) pan only
  - Momentum scrolling: Enabled for smooth panning
  - Pan boundaries: Prevents panning beyond data range
- **Synchronization Algorithm**:
  - Triggered on zoom/pan completion callbacks
  - Prevents infinite loops with synchronization flag
  - Calculates relative position in original time range
  - Applies same relative zoom to all charts in active Fragment
  - Detects full zoom (within 1% tolerance) and resets all charts
- **Reset Zoom**:
  - Floating Action Button (FAB) or toolbar button for reset
  - Clears zoom state and restores original time range
  - Uses `chart.fitScreen()` or manual axis reset
  - Smooth animation (300ms) for better UX
  - Button visible only when zoomed in
- **Tab Isolation**: 
  - Each Fragment maintains independent zoom/pan state
  - Synchronization only affects charts in active Fragment
  - Original ranges stored per chart per Fragment
- **Mobile-Specific Features**:
  - Haptic feedback on zoom/pan actions (optional)
  - Visual indicator when zoomed (subtle border or shadow)
  - Chart scrollable horizontally when zoomed
  - Vertical scroll for multiple charts in Fragment

**Acceptance Criteria:**
- User can zoom with pinch gesture (two-finger pinch) on any chart
- User can double-tap to zoom in/out
- User can pan by dragging with single finger when zoomed
- Zooming one chart synchronizes all charts to the same time range
- "Reset Zoom" button (FAB or toolbar) restores all charts to full time range
- Reset Zoom button appears when zoomed in
- Charts maintain synchronization during zoom/pan operations
- Touch gestures are responsive and smooth
- Charts scroll horizontally when zoomed beyond screen width

---

## **FR7: Knock Events Detail Table**
**Description:** The application must display detailed knock events in a sortable, filterable RecyclerView optimized for mobile.

**Acceptance Criteria:**
- RecyclerView displays rows with card-based layout (Material Design cards)
- Each row displays:
  - Time (s) with duration for grouped events (primary text)
  - Knock Retard (°) (secondary text)
  - RPM, Throttle (%), Load (g/rev), A/F Ratio (λ) (supporting text)
  - Severity (with color-coded chips/badges)
- Table is sortable via menu options or header tap
- Sort direction toggles (ascending/descending)
- Sort indicators (↑/↓) appear in header or menu
- RecyclerView updates efficiently when filters are applied (uses DiffUtil)
- Horizontal scrolling for wide content (optional, or wrap text)
- Pull-to-refresh support (optional, for re-analysis)
- Card elevation and ripple effects for touch feedback
- Swipe actions (optional, for quick actions)

---

## **FR8: Search and Filter Functionality**
**Description:** The application must allow users to search and filter knock events using Android UI components.

**Acceptance Criteria:**
- Search input uses Material Design SearchView in toolbar or as standalone component
- Search filters events by time, knock retard, RPM, throttle, or severity
- Severity filter uses Material Design chips or dropdown menu
  - Options: "All", "Mild", or "Severe"
  - Selected chip highlighted with accent color
- Search is case-insensitive
- Filters work together (AND logic)
- RecyclerView updates efficiently in real-time as user types (debounced, 300ms delay)
- Empty search shows all events matching severity filter
- Search icon in toolbar expands to SearchView
- Clear button appears when search has text
- Keyboard automatically shows when search is focused
- Keyboard "Done" or "Search" action triggers filter

---

## **FR9: Progress Tracking**
**Description:** The application must show progress during file processing using Android progress components.

**Implementation Details:**
- **Progress UI**: ProgressDialog or ProgressBar in layout with text and percentage
  - Material Design ProgressDialog (deprecated but still usable) or custom dialog
  - Or ProgressBar in CoordinatorLayout with Snackbar-style appearance
  - Cancelable: false (prevents user from canceling mid-processing)
- **Update Mechanism**: 
  - Uses `LiveData<ProgressState>` or `Flow<Int>` for progress updates
  - Updates posted to main thread from background coroutine
  - Clamps percentage to 0-100% range
  - Updates progress bar via `setProgress(percent)`
  - Updates text via `setMessage(text)` or TextView
- **Progress Stages**:
  - 0%: "Starting..."
  - 10-40%: "Parsing CSV file..." (mapped from parser progress)
  - 40%: "CSV parsed successfully"
  - 45%: "Analyzing data..."
  - 50%: "Detecting knock events..."
  - 60%: "Analyzing boost control..."
  - 70%: "Analysis complete"
  - 75%: "Updating interface..."
  - 80%: "Rendering charts and statistics..."
  - 100%: "Complete!"
- **Progress Callback**: Parser provides progress (0-100%)
  - Mapped to 10-40% of total processing
  - Throttled to update every 50 rows or 0.5% change
  - Posted to main thread via `Handler` or `CoroutineScope(Dispatchers.Main)`
- **Completion**: Progress dialog dismissed after 500ms delay to show 100%

**Acceptance Criteria:**
- Progress dialog/bar appears during file processing
- Progress updates from 0% to 100%
- Progress text shows current operation:
  - "Starting..."
  - "Parsing CSV file..."
  - "Detecting knock events..."
  - "Updating interface..."
  - "Calculating statistics..."
  - "Rendering charts..."
  - "Updating anomaly table..."
  - "Complete!"
- Progress dialog hides after completion (after 500ms delay)
- Progress percentage displays as integer
- Progress updates don't block UI thread
- Progress visible even when app goes to background (optional notification)

---

## **FR10: Data Processing and Validation**
**Description:** The application must process and validate ECU log data correctly.

**Acceptance Criteria:**
- Converts numeric columns to proper number types
- Handles missing or null values (defaults to 0)
- Validates time column exists and is numeric
- Filters out invalid rows (missing time)
- Handles various column name formats and encoding issues
- Processes all expected ECU parameters:
  - Time, RPM, Throttle, Knock Retard, AFR, Load, Boost, Temperatures, etc.

---

## **FR11: User Interface Responsiveness**
**Description:** The application UI must remain responsive during processing on mobile devices.

**Acceptance Criteria:**
- UI does not freeze during large file processing (all work on background threads)
- Loading indicator (ProgressDialog or ProgressBar) appears during initial processing
- Progress updates posted to main thread (LiveData/Flow)
- Charts render without blocking main thread
- RecyclerView table updates without blocking (uses DiffUtil for efficient updates)
- Application handles errors gracefully with user-friendly Snackbar messages
- Background processing uses WorkManager for very large files
- UI remains responsive during chart rendering (rendered in background, displayed on main thread)
- Proper handling of configuration changes (screen rotation) without losing progress
- Memory-efficient: avoids OutOfMemoryError with large datasets

---

## **FR12: Android Application Integration**
**Description:** The application must run as a native Android application following Material Design guidelines.

**Acceptance Criteria:**
- Application launches as Android Activity
- File picker uses Android Storage Access Framework (SAF)
- Application works on Android 13+ (API 33+)
- Follows Material Design 3 guidelines
- Proper Android lifecycle management (onCreate, onPause, onResume, onDestroy)
- Application can be installed via APK or Google Play Store
- Supports both portrait and landscape orientations
- Handles configuration changes (screen rotation) without data loss
- Follows Android accessibility guidelines (TalkBack support, minimum touch targets)
- Proper permission handling for file access (Android 13+ scoped storage)

---

## **FR13: Tab Navigation System**
**Description:** Provide a bottom navigation interface to switch between different analysis views (Knock Analysis, Boost Control, Air/Fuel Ratio, Short Term Fuel Trim, and Long Term Fuel Trim).

**Acceptance Criteria:**
- Bottom navigation bar is displayed at the bottom of the screen (Material Design pattern)
- Five tabs are available: "Knock Analysis", "Boost Control", "Air/Fuel Ratio", "Short Term Fuel Trim", and "Long Term Fuel Trim"
- Tab icons: Use Material Design icons (e.g., warning for knock, speed for boost, gauge for AFR, etc.)
- Tab labels: Short labels or icons-only with tooltips (for space efficiency)
- Active tab is visually highlighted (selected state with accent color)
- Tapping a tab switches to that Fragment's content
- Only one Fragment's content is visible at a time
- Fragments are properly added/replaced when switching tabs
- Default active tab is "Knock Analysis" when file is first loaded
- Fragment state persists when switching between tabs (data is cached, charts persist)
- Bottom navigation remains visible and functional after file processing
- Charts persist across tab switches (not re-rendered if they already exist)
- Navigation follows Android back button behavior (returns to previous tab or exits app)
- Bottom navigation hides on scroll (optional, for more screen space)

---

## **FR14: Tab Management and Caching**
**Description:** Manage multiple analysis tabs with cached results and proper initialization.

**Implementation Details:**
- **TabManager Initialization**: Created in `DOMContentLoaded` event handler
- **Tab Registration**:
  ```javascript
  tabManager.registerTab('knock', KnockAnalysisTab, knockDetector);
  tabManager.registerTab('boost', BoostControlTab, boostAnalyzer);
  tabManager.registerTab('afr', AFRAnalysisTab, afrAnalyzer);
  tabManager.registerTab('fueltrim', FuelTrimTab, fuelTrimAnalyzer);
  tabManager.registerTab('longtermfueltrim', LongTermFuelTrimTab, longTermFuelTrimAnalyzer);
  ```
- **Tab Storage**: `Map<tabId, {module, analyzer, initialized}>`
- **Cache Structure**: `Map<tabId, analysisResults>`
- **Switch Tab Flow**:
  1. Validate tab exists
  2. Update active tab ID
  3. Hide all tab contents/buttons (CSS class manipulation)
  4. Show active tab content/button
  5. Initialize tab if not done (lazy initialization)
  6. Run analysis if not cached
  7. Render tab with cached data (deferred with `setTimeout(0)` for UI responsiveness)
- **Cache Clearing**: `clearCache()` called at start of file processing
  - Clears cache Map
  - Resets `initialized` flag for all tabs
- **Error Handling**: Try-catch blocks around initialization and rendering
  - Errors logged to console, don't block tab switching

**Acceptance Criteria:**
- TabManager class initializes on application startup
- Each tab is registered with its module and analyzer
- Tab modules are initialized only once (lazy initialization)
- Analysis results are cached per tab to avoid re-computation
- Cache is cleared when a new file is loaded
- Switching tabs retrieves cached data if available
- If no cached data exists, analysis runs automatically when tab is switched
- Tab state (initialized flag) is properly managed
- Each tab maintains its own chart instances and state

---

## **FR15: Boost Control Analysis**
**Description:** Analyze boost control system accuracy by comparing boost targets to actual boost pressure.

**Implementation Details:**
- **Analyzer Class**: `BoostControlAnalyzer` in `analysis/boostControlAnalyzer.js`
- **Column Detection Algorithm** (`findColumn()`):
  - Multi-stage matching: exact match → case-insensitive → partial match → keyword-based
  - Normalizes strings (removes special chars, spaces, parentheses)
  - Keyword matching: looks for 2+ relevant keywords (e.g., "boost" + "target")
  - Supports 10+ variations for each column type
- **Boost Target Column Variations** (12 variations):
  - "Boost Target (kPa)", "Boost Target", "BoostTarget", "Target Boost", "Boost Setpoint", etc.
- **Actual Boost Column Variations** (13 variations):
  - "Manifold Absolute Pressure (kPa)", "Manifold Air Pressure - Filtered (kPa)", "MAP", "Boost Pressure", etc.
- **Wastegate Column Variations** (12 variations):
  - "Wastegate Duty Cycle (%)", "Wastegate DC", "WG Duty", "Wastegate Duty", etc.
- **Data Filtering**:
  - Filters to only include rows where `actualBoost >= 100 kPa` (excludes atmospheric/vacuum)
  - Skips overshoot events at low throttle (< 30%)
  - Skips undershoot events when throttle ≤ 50%
- **Event Detection Thresholds**:
  - `overshootThreshold = 5.0 kPa` (error > 5.0)
  - `undershootThreshold = -5.0 kPa` (error < -5.0)
  - `targetTolerance = 10.0 kPa` (updated from 2.0 in implementation)
- **Event Grouping**:
  - `groupingTimeWindow = 0.5 seconds` (500ms)
  - Groups events by type (overshoot, undershoot, normal)
  - Filters grouped events by minimum duration:
    - Overshoot: minimum 0.25 seconds
    - Undershoot: minimum 0.5 seconds
- **Error Calculation**:
  - `boostError = actualBoost - boostTarget`
  - `boostErrorPercent = (boostError / boostTarget) * 100` (if target > 0)
- **Statistics Calculated**:
  - Average boost error (absolute value)
  - Maximum overshoot/undershoot
  - Percentage of time within target range
  - Count of overshoot/undershoot events
  - Average wastegate duty cycle
- **Error Handling**:
  - Returns empty result structure if required columns not found (allows tab to render)
  - Logs available columns to console for debugging
  - Shows UI warning message with column detection info

**Acceptance Criteria:**
- Analyzer finds boost-related columns with flexible matching:
  - Boost Target: "Boost Target (kPa)", "Boost Target", "BoostTarget"
  - Actual Boost: "Manifold Absolute Pressure (kPa)", "Manifold Air Pressure - Filtered (kPa)", "Manifold Pressure", "MAP"
  - Wastegate: "Wastegate Duty Cycle (%)", "Wastegate DC", "WG Duty"
- Calculates boost error for each data point (actual - target)
- Calculates boost error percentage relative to target
- Identifies overshoot events (error > 5.0 kPa above target)
- Identifies undershoot events (error < -5.0 kPa below target)
- Determines "in target" range (error within ±10.0 kPa tolerance - implementation detail)
- Analysis completes successfully even if wastegate column is missing
- Handles missing or invalid boost data gracefully (defaults to 0)
- Analysis runs automatically during file processing (at 60% progress)

---

## **FR16: Boost Control Statistics Display**
**Description:** Display summary statistics for boost control performance.

**Acceptance Criteria:**
- Displays maximum overshoot value in kPa
- Displays percentage of time boost was within target range (±2.0 kPa)
- Displays count of overshoot events
- Displays count of undershoot events
- All statistics are formatted with appropriate decimal places (2 decimal places)
- Statistics update when boost control tab is rendered
- Statistics display "0.0" or "0" when no data is available
- Statistics only calculated for data points where actual boost >= 100 kPa (filters out non-boost conditions)

---

## **FR17: Boost Control Chart Visualization**
**Description:** Display interactive charts showing boost control performance over time.

**Implementation Details:**
- **Data Filtering**: Charts only show data where `actualBoost >= 100 kPa` (matches analyzer filtering)
- **Gap Breaking**: `breakAtGaps()` function inserts NaN values when time gap > 1 second (prevents misleading line connections)
- **Boost Target vs Actual Chart**:
  - Dataset 1: Boost Target (blue, `rgb(0, 123, 255)`)
  - Dataset 2: Actual Boost (green, `rgb(40, 167, 69)`)
  - Dataset 3: Throttle Position (gray, dashed, optional toggle)
  - Dataset 4: Overshoot events (red points, `pointRadius: 6`)
  - Dataset 5: Undershoot events (yellow points, `pointRadius: 6`)
  - Dual Y-axis: Left for boost (kPa), Right for throttle (%) when throttle enabled
- **Boost Error Chart**:
  - Dataset 1: Boost Error line (red, `rgb(220, 53, 69)`)
  - Dataset 2: Zero reference line (gray, dashed, `rgb(153, 153, 153)`)
  - Dataset 3: Throttle Position (gray, dashed, optional)
  - Y-axis: "Error (kPa)" with zero line at center
- **Wastegate Chart**:
  - Dataset 1: Wastegate Duty Cycle (yellow, `rgb(255, 193, 7)`)
  - Dataset 2: Overshoot events (red points)
  - Dataset 3: Undershoot events (yellow points)
  - Dataset 4: Throttle Position (gray, dashed, optional)
  - Only renders if wastegate column found
- **Throttle Toggle**: 
  - Checkbox control to show/hide throttle position overlay
  - State stored in `tab.module.showThrottle`
  - Re-renders charts when toggled
- **Chart Options**: Same zoom/pan configuration as knock charts (synchronized within tab)

**Acceptance Criteria:**
- **Boost Target vs Actual Chart:**
  - Displays boost target as blue line
  - Displays actual boost as green line
  - Marks overshoot events with red points
  - Marks undershoot events with yellow points
  - Both lines are continuous over time
- **Boost Error Over Time Chart:**
  - Displays boost error (actual - target) as red line
  - Displays zero reference line (dashed gray line)
  - Y-axis labeled as "Error (kPa)"
  - Shows positive errors (overshoot) above zero line
  - Shows negative errors (undershoot) below zero line
- **Wastegate Duty Cycle Chart:**
  - Displays wastegate duty cycle as yellow line (if data available)
  - Marks overshoot events with red points
  - Marks undershoot events with yellow points
  - Chart is hidden or shows message if wastegate data is not available
- All charts use time (seconds) as X-axis
- Charts support zoom and pan functionality (synchronized within tab)
- Charts persist across tab switches (not re-rendered if they already exist)
- Charts render without errors for large datasets
- Charts are responsive and maintain aspect ratio
- Charts only display data where actual boost >= 100 kPa (filters out non-boost conditions)
- Lines break at time gaps > 1 second (prevents misleading connections between distant data points)
- Throttle position toggle allows showing/hiding throttle overlay on all charts

---

## **FR18: Boost Control Events Detail Table**
**Description:** Display detailed boost control events in a sortable, filterable table.

**Acceptance Criteria:**
- Table displays columns:
  - Time (s) with duration for grouped events - formatted to 2 decimal places, duration to 3 decimal places
  - Boost Target (kPa) - formatted to 2 decimal places
  - Actual Boost (kPa) - formatted to 2 decimal places
  - Error (kPa) - formatted to 2 decimal places (can be positive or negative, shows max error for grouped events)
  - Error (%) - formatted to 2 decimal places with % symbol (shows max error percent for grouped events)
  - Wastegate DC (%) - formatted to 1 decimal place, or "N/A" if not available
  - Event Type - color-coded badge (overshoot=red, undershoot=yellow, normal=default)
- Table is sortable by clicking column headers
- Sort direction toggles (ascending/descending) on repeated clicks
- Sort indicators (↑/↓) appear in column headers
- Table updates when filters are applied
- Table shows only events that deviate from target (overshoot, undershoot, or outside tolerance)
- Table displays grouped events with duration when events are grouped within time windows

---

## **FR19: Boost Control Search and Filter**
**Description:** Search and filter boost control events by various criteria.

**Acceptance Criteria:**
- Search input filters events by:
  - Time value
  - Boost target value
  - Actual boost value
  - Boost error value
  - Event type (overshoot, undershoot, normal)
- Event type dropdown filter with options:
  - "All Event Types" - shows all events
  - "Overshoot" - shows only overshoot events
  - "Undershoot" - shows only undershoot events
  - "Normal" - shows only normal events (within tolerance)
- Search is case-insensitive
- Filters work together (AND logic - both search and event type must match)
- Table updates in real-time as user types in search field
- Empty search shows all events matching event type filter
- Filter state persists when switching tabs and returning

---

## **FR20: Tab-Specific Chart Synchronization**
**Description:** Synchronize zoom and pan operations across charts within the same tab.

**Acceptance Criteria:**
- Zooming one chart in a tab synchronizes all charts in that tab to the same time range
- Panning one chart in a tab synchronizes all charts in that tab
- Charts in different tabs maintain independent zoom/pan states
- "Reset Zoom" button resets zoom for all charts in the active tab only
- Chart synchronization works for both Knock Analysis and Boost Control tabs
- Synchronization does not affect charts in inactive tabs
- Original time ranges are stored per chart per tab

---

## **FR21: Fragment Module Architecture**
**Description:** Support modular Fragment architecture for easy extension with new analysis types.

**Implementation Details:**
- **Navigation Component**: Android Navigation Component manages Fragment switching
  - Bottom navigation bar controls Fragment navigation
  - Navigation graph defined in `res/navigation/nav_graph.xml`
  - Each Fragment has unique ID ('knock', 'boost', 'afr', 'fueltrim', 'longtermfueltrim')
- **Fragment Interface**:
  ```kotlin
  abstract class AnalysisFragment : Fragment() {
    protected lateinit var viewModel: AnalysisViewModel
    protected val charts = mutableMapOf<String, LineChart>()
    protected val chartOriginalRanges = mutableMapOf<String, Pair<Float, Float>>()
    protected var currentSort: SortState? = null
    
    abstract fun initializeViews(view: View)
    abstract fun render(analysisData: AnalysisResult)
    abstract fun updateStatistics()
    abstract fun renderCharts()
    abstract fun updateTable()
    abstract fun handleSort(column: String)
  }
  ```
- **Fragment Registration**:
  - Fragments registered in navigation graph XML
  - Each Fragment gets unique ID and route
  - Analyzer instance created in ViewModel
  - Fragment receives ViewModel via dependency injection or factory
- **View Binding**:
  - Each Fragment uses ViewBinding for type-safe view access
  - View IDs prefixed with Fragment purpose (e.g., `knock_total_events`, `boost_max_overshoot`)
  - Prevents ID conflicts between Fragments
- **State Management**:
  - Each Fragment maintains independent state via ViewModel
  - State preserved when switching Fragments (ViewModel survives)
  - State cleared when new file loaded (`clearCache()` in ViewModel)
- **Lazy Initialization**:
  - `onViewCreated()` called when Fragment view is created
  - ViewModel initialization happens once per Fragment
  - Charts only rendered if they don't exist (persist across Fragment switches)
- **Adding New Fragments**:
  1. Create analyzer class (extends analysis logic)
  2. Create Fragment class (extends `AnalysisFragment`)
  3. Create Fragment layout XML file
  4. Add Fragment to navigation graph
  5. Add bottom navigation menu item

**Acceptance Criteria:**
- Each Fragment is implemented as a separate class with standard interface:
  - `initializeViews()` method for setting up view references and listeners
  - `render(analysisData)` method for rendering Fragment content
  - `updateStatistics()` method for updating statistics display
  - `renderCharts()` method for rendering charts
  - `updateTable()` method for updating RecyclerView display
- Fragments maintain their own chart instances and state via ViewModel
- Fragments can access shared DataProcessor via ViewModel
- Fragments are registered in navigation graph during app initialization
- New Fragments can be added by creating new Fragment class and adding to navigation graph
- Fragments handle their own view references via ViewBinding

---

## **FR23: Tab-Specific UI Elements**
**Description:** Each tab maintains its own UI elements and controls independently.

**Acceptance Criteria:**
- Knock Analysis tab has its own:
  - Statistics panel with knock-specific metrics
  - Charts (knock retard, RPM, throttle, AFR)
  - Table with knock events
  - Search input and severity filter
- Boost Control tab has its own:
  - Statistics panel with boost-specific metrics
  - Charts (boost target vs actual, boost error, wastegate)
  - Table with boost control events
  - Search input and event type filter
  - Throttle position toggle
- Air/Fuel Ratio tab has its own:
  - Statistics panel with AFR-specific metrics
  - Charts (target vs measured AFR, AFR error)
  - Table with AFR events
  - Search input and event type filter
  - AFR/Lambda unit toggle
  - Data smoothing toggle
- Short Term Fuel Trim tab has its own:
  - Statistics panel with fuel trim-specific metrics
  - Charts (fuel trim over time)
  - Table with fuel trim events
  - Search input and event type filter
  - Throttle position toggle
- Long Term Fuel Trim tab has its own:
  - Statistics panel with fuel trim-specific metrics
  - Charts (fuel trim over time)
  - Table with fuel trim events
  - Search input and event type filter
  - Throttle position toggle
- UI elements are properly namespaced with tab ID prefix (e.g., "knock-", "boost-", "afr-", "fueltrim-", "longtermfueltrim-")
- Each tab's controls only affect that tab's content
- Switching tabs preserves filter/search state within each tab
- Table sorting state is maintained per tab independently

---

## **FR24: Air/Fuel Ratio Analysis**
**Description:** Analyze air/fuel ratio control accuracy by comparing target AFR to measured AFR.

**Implementation Details:**
- **Analyzer Class**: `AFRAnalyzer` in `analysis/afrAnalyzer.js`
- **Column Detection Algorithm**:
  - Target AFR: "Power Mode - Fuel Ratio Target (λ)", "Fuel Ratio Target", "AFR Target", "Commanded AFR", etc. (14+ variations)
  - Measured AFR: "Air/Fuel Sensor #1 (λ)", "AFR Sensor #1", "Lambda Sensor #1", "O2 Sensor", etc. (14+ variations)
  - Multi-stage matching: exact → case-insensitive → partial → keyword-based
- **Data Filtering**:
  - Skips records where target AFR = 1.0 (stoichiometric/idle state)
  - Skips invalid values (0 or NaN)
  - Filters lean/rich events at low throttle (< 15%)
  - Only counts "time in target" for throttle >= 15%
- **Event Detection Thresholds**:
  - `leanThreshold = 0.05 λ` (measured > target by 0.05)
  - `richThreshold = -0.05 λ` (measured < target by 0.05)
  - `targetTolerance = 0.02 λ` (within ±0.02 is "in target")
- **Event Grouping**:
  - `groupingTimeWindow = 1.0 seconds` (1000ms)
  - Groups events by type (lean, rich, normal) separately
  - Most severe error (largest absolute) preserved in grouped event
  - Duration calculated for grouped events
- **Error Calculation**:
  - `afrError = measuredAFR - targetAFR`
  - Positive error = lean (too much air)
  - Negative error = rich (too much fuel)
- **Statistics Calculated**:
  - Average AFR error (absolute value)
  - Maximum lean deviation (positive error)
  - Maximum rich deviation (negative error)
  - Percentage of time within target range (throttle >= 15%)
  - Count of lean/rich events
- **Unit Conversion**:
  - Lambda (λ) is primary unit
  - AFR conversion: AFR = λ × 14.7
  - Toggle allows switching between lambda and AFR display
- **Error Handling**:
  - Returns empty result structure if required columns not found
  - Logs available columns to console
  - Shows UI warning with column detection info

**Acceptance Criteria:**
- Analyzer finds AFR-related columns with flexible matching:
  - Target AFR: "Power Mode - Fuel Ratio Target (λ)", "Fuel Ratio Target", "AFR Target", "Commanded AFR", etc.
  - Measured AFR: "Air/Fuel Sensor #1 (λ)", "AFR Sensor #1", "Lambda Sensor #1", "O2 Sensor", etc.
- Calculates AFR error for each data point (measured - target)
- Calculates AFR error percentage relative to target
- Identifies lean events (error > 0.05 λ above target)
- Identifies rich events (error < -0.05 λ below target)
- Determines "in target" range (error within ±0.02 λ tolerance)
- Filters out events at low throttle (< 15%)
- Skips stoichiometric target values (λ = 1.0)
- Groups events within 1.0 seconds into single events
- Analysis runs automatically during file processing (at 65% progress)
- Handles missing or invalid AFR data gracefully

---

## **FR25: Global Data Smoothing**
**Description:** Provide a global data smoothing toggle that applies moving average smoothing to all chart data across all tabs.

**Implementation Details:**
- **Global Toggle**: Material Design Switch in toolbar or settings menu
  - Icon: "smooth" or "trending_flat" Material icon
  - Accessible via toolbar menu or settings drawer
- **Smoothing Algorithm**: Moving average with configurable window size
  - Default window size: 5 points
  - Preserves NaN values (gaps) without smoothing
  - Only averages valid numeric values
- **Configuration**: Stored in SharedPreferences or ViewModel:
  ```kotlin
  data class SmoothingConfig(
    val enabled: Boolean = true,  // Enabled by default when log file is loaded
    val windowSize: Int = 5
  )
  ```
- **Smoothing Function**: `applyDataSmoothing(dataList: List<Double>, windowSize: Int, enabled: Boolean): List<Double>`
  - Returns original list if disabled or windowSize <= 1
  - Calculates moving average for each point using half-window on each side
  - Handles edge cases (start/end of list)
- **Application**:
  - Applied to all chart data lists before rendering
  - Applied in Knock Analysis, Boost Control, and AFR Fragments
  - Smooths: knock retard, RPM, throttle, AFR, boost targets, boost actual, boost errors, wastegate DC
- **Zoom Preservation**: When smoothing toggle changes, charts re-render while preserving zoom state
  - Zoom state saved before re-render
  - Saved zoom state restored after chart re-creation
  - Smooth animation (300ms) for better UX

**Acceptance Criteria:**
- Global "Enable Data Smoothing" switch is visible in toolbar menu or settings
- Smoothing is enabled by default when log file is loaded
- Toggle state persists during session (until file reload)
- Smoothing applies to all charts in all Fragments when enabled
- Moving average window size is 5 points (default)
- NaN values (gaps) are preserved without smoothing
- Charts re-render immediately when toggle changes
- Zoom state is preserved when smoothing is toggled
- Smoothing does not affect event markers (points)
- Smoothing can be enabled/disabled independently of other settings
- Toggle has visual feedback (switch animation)

---

## **FR26: Tap-to-Zoom on Table Rows**
**Description:** Enable users to tap RecyclerView rows to zoom charts to that specific event.

**Implementation Details:**
- **RecyclerView Row Enhancement**: 
  - Each ViewHolder stores event data in data class:
    - `eventTime`: Event start time
    - `eventDuration`: Event duration (if grouped)
  - Card has ripple effect for touch feedback
  - Long-press shows context menu with "Zoom to event" option (optional)
- **Zoom Function**: `zoomChartsToEvent(eventTime, eventDuration, bufferSeconds)`
  - Calculates zoom range: event time ± buffer, or event time + duration ± buffer
  - Default buffer: 3 seconds
  - Applies zoom to all charts in active Fragment
  - Uses chart's `zoomToTimeRange()` method
  - Synchronizes all charts after zoom
- **Implementation**:
  - Works in all Fragments (Knock Analysis, Boost Control, AFR)
  - Click listener added to each ViewHolder in RecyclerView adapter
  - Tap handler calls zoom function via ViewModel or Fragment
  - Function accessible via ViewModel or Fragment reference
- **Visual Feedback**:
  - Row tap: Ripple effect (Material Design)
  - Card elevation change on tap
  - Optional: Brief animation or highlight when zooming
  - Snackbar message: "Zoomed to event at [time]s" (optional)

**Acceptance Criteria:**
- RecyclerView rows are tappable (ripple effect on tap)
- Tapping a row zooms all charts in the active Fragment to that event
- Zoom includes buffer time (3 seconds) before and after event
- For grouped events, zoom includes the full event duration plus buffer
- Charts are synchronized after zoom
- Visual feedback on tap (ripple effect, card elevation)
- Works in all Fragments (Knock Analysis, Boost Control, AFR)
- Does not affect charts in inactive Fragments
- Smooth animation when zooming to event

---

## **FR27: Throttle Position Display**
**Description:** Display throttle position overlay on boost control charts for context.

**Implementation Details:**
- **Toggle Control**: Material Design Switch in boost control Fragment header/toolbar
- **State Management**: Stored in Fragment ViewModel (default: true)
- **Chart Integration**:
  - Added as additional dataset to all boost charts
  - Color: gray (`#808080`)
  - Style: dashed line (MPAndroidChart LineDataSet with `setDashPathEffect`)
  - Width: 2dp (thinner than main data)
  - No point markers (continuous line)
- **Dual Y-Axis**:
  - Left Y-axis: Primary data (boost pressure, error, wastegate DC)
  - Right Y-axis: Throttle position (%)
  - Grid lines: Only shown for left axis (right axis grid disabled)
- **Chart Updates**:
  - Charts re-render when toggle changes
  - Data applied through breakAtGaps and smoothing functions
  - Works on all boost charts: Target vs Actual, Error, Wastegate
  - Smooth animation when toggling

**Acceptance Criteria:**
- "Show Throttle Position" switch is visible in boost control Fragment header/toolbar
- Switch is checked by default
- When enabled, throttle position displayed on all boost control charts
- Throttle line is gray and dashed for visual distinction
- Dual Y-axis: Left for primary data, Right for throttle (%)
- Throttle line breaks at time gaps > 1 second
- Throttle line respects data smoothing toggle
- Charts update immediately when toggle changes
- Toggle state persists when switching tabs and returning
- Switch has visual feedback (Material Design animation)

---

## **FR28: Chart Gap Breaking**
**Description:** Break chart lines at time gaps greater than 1 second to prevent misleading connections between distant data points.

**Implementation Details:**
- **Gap Detection**: `breakAtGaps(dataArray, timeArray)` helper function
  - Iterates through time array
  - Detects gaps > 1.0 second between consecutive points
  - Inserts NaN value at point before gap
- **Chart Behavior**:
  - Chart.js `spanGaps: false` setting prevents line connection across NaN
  - Creates visual break in line at gap
- **Application**:
  - Applied to all time-series data arrays before chart rendering
  - Used in Knock Analysis, Boost Control, and AFR tabs
  - Applied before smoothing (smoothing preserves NaN values)

**Acceptance Criteria:**
- Chart lines break at time gaps greater than 1 second
- No misleading line connections between distant data points
- Gap breaks visible in all charts (knock, boost, AFR)
- Gap breaking applies to all data series (not just events)
- Gap breaks preserved when data smoothing is enabled (NaN values not smoothed)
- Gap breaking does not affect event markers (points)

---

## **FR29: Boost Control Data Filtering**
**Description:** Filter boost control data to only show relevant boost conditions (actual boost >= 100 kPa).

**Implementation Details:**
- **Filtering Logic**: 
  - Applied during chart rendering and event analysis
  - Condition: `actualBoost >= 100 kPa`
  - Filters out atmospheric pressure, vacuum, and low boost conditions
- **Application**:
  - Filters data before creating charts
  - Statistics only calculated for filtered data
  - Events only created for filtered data points
- **Rationale**:
  - Reduces noise from idle/low throttle periods
  - Focuses analysis on actual boost conditions
  - Improves chart clarity and relevance

**Acceptance Criteria:**
- Charts only display data where actual boost >= 100 kPa
- Statistics only calculated for filtered data
- Events only created for filtered data points
- Filtering applies to all boost control charts
- Filtering reduces visual clutter from non-boost periods
- User is aware filtering is applied (through chart data range)

---

## **FR22: Multi-Tab File Processing**
**Description:** Process file data for all registered tabs during file loading.

**Implementation Details:**
- **Processing Pipeline** (in `processFile()` function):
  1. CSV Parsing (10-40% progress): `DataProcessor.parseCSV()`
  2. Analyzer Initialization (45% progress): Set `dataProcessor` on all analyzers
  3. Knock Analysis (50% progress): `knockDetector.detectKnockEvents()`
  4. Boost Analysis (60% progress): `boostAnalyzer.analyze()`
  5. AFR Analysis (65% progress): `afrAnalyzer.analyze()`
  6. Short Term Fuel Trim Analysis (67% progress): `fuelTrimAnalyzer.analyze()`
  7. Long Term Fuel Trim Analysis (68% progress): `longTermFuelTrimAnalyzer.analyze()`
  8. UI Update (75% progress): Show content area, hide drop zone
  9. Tab Rendering (80% progress): `tabManager.switchTab(activeTabId)`
  10. Complete (100% progress): Hide progress bar after 500ms delay
- **Cache Management**:
  - Cache cleared at start: `tabManager.clearCache()`
  - Results stored: `tabManager.cache.set('knock', {events})` and `tabManager.cache.set('boost', analysisResults)`
  - Cache persists until new file loaded
- **Error Handling**:
  - Each analysis wrapped in try-catch
  - Failed analysis doesn't block other tabs
  - Error logged to console, null result cached
- **Progress Updates**:
  - Uses `LiveData<ProgressState>` or `Flow<Int>` for progress updates
  - Progress posted to main thread via `Handler` or `CoroutineScope(Dispatchers.Main)`
  - Progress clamped to 0-100%
  - Text messages indicate current operation
- **Global Data Access**:
  - `dataProcessor` stored in shared ViewModel or Repository
  - Analyzers receive `dataProcessor` reference via constructor or property assignment
  - Data accessible to all Fragments via ViewModel

**Acceptance Criteria:**
- When a file is loaded, all registered analyzers are initialized with dataProcessor
- Knock analysis runs during file processing (at 50% progress)
- Boost control analysis runs during file processing (at 60% progress)
- AFR analysis runs during file processing (at 65% progress)
- Short term fuel trim analysis runs during file processing (at 67% progress)
- Long term fuel trim analysis runs during file processing (at 68% progress)
- Analysis results are cached for each tab
- Active tab is rendered after file processing completes (at 80% progress)
- Inactive tabs are not rendered until user switches to them
- Cache is cleared when a new file is loaded
- Progress messages indicate which analysis is running
- If an analysis fails, other tabs continue to process

---

## Additional Implementation Notes

### Error Handling Strategy
- **File Loading**: Try-catch with Snackbar messages for file read errors
- **CSV Parsing**: Exception handling with user-friendly error messages
- **Column Detection**: Graceful fallbacks with Log warnings
- **Chart Rendering**: Null checks before chart creation
- **Fragment Switching**: Error logging without blocking UI
- **Column Info Display**: User-friendly UI warnings when required columns are not found
  - Material Design Card with warning styling (yellow/amber accent)
  - Shows which columns are being searched for
  - Displays available columns in expandable/collapsible Material Design expansion panel
  - Highlights potential matching columns (e.g., pressure-related for boost)
  - Provides Logcat logging for debugging
  - Implemented in all analysis Fragments (Boost, AFR, Fuel Trim, Long Term Fuel Trim)
  - Allows Fragments to render with empty/default values when columns missing
  - Returns empty result structures instead of null to prevent crashes

### Performance Optimizations
- **Progress Throttling**: Updates limited to every 50 rows or 0.5% change
- **Chart Reuse**: Charts only recreated if they don't exist
- **Lazy Rendering**: Inactive Fragments not rendered until switched to
- **Data Filtering**: Boost analysis filters to relevant data points (>= 100 kPa)
- **Event Grouping**: Reduces event count for display (knock: 100ms, boost: 500ms, AFR: 1000ms, fuel trim: 500ms windows)
- **Background Processing**: Large file processing in background threads (Coroutines/WorkManager)
- **Memory Management**: Efficient data structures, avoid memory leaks
- **Chart Sampling**: Data sampling for very large datasets (> 10,000 points)

### Data Structures
- **DataProcessor**: Stores parsed CSV data as `List<Map<String, Any>>` or custom data class
  - Provides utility methods: `getData()`, `getColumns()`, `getColumnIndex()`, `getTimeRange()`, `getValueAtTime()`
  - Accessible via ViewModel or Repository for Fragment access
- **Knock Events**: `List<KnockEvent>` data class with severity, time, parameters
- **Boost Events**: `List<BoostEvent>` data class with type, error, duration
- **AFR Events**: `List<AFREvent>` data class with type (lean/rich), error, duration
- **Fuel Trim Events**: `List<FuelTrimEvent>` data class with type (positive/negative), trim value, duration
- **Fragment Cache**: `Map<String, AnalysisResult>` structure for O(1) lookup of analysis results

### UI/UX Features
- **Responsive Design**: ConstraintLayout and LinearLayout with weights for flexible layouts
- **Material Design**: Follows Material Design 3 guidelines (colors, typography, elevation)
- **Visual Feedback**: Ripple effects, card elevation, touch feedback
- **Loading States**: ProgressDialog or ProgressBar with Material Design styling
- **Error Messages**: Material Design Snackbar or AlertDialog for errors
- **Column Info Display**: Material Design Cards with expansion panels in all Fragments when required columns not found
  - Visual warning cards with color-coded styling (yellow/amber for warnings)
  - Expandable details sections showing all available columns
  - Potential column suggestions (e.g., pressure columns for boost analysis)
  - Logcat logging for technical debugging
- **Table Interactions**: Sortable RecyclerView columns, real-time search via SearchView, filter chips
- **Touch Optimizations**: Minimum 44dp touch targets, haptic feedback (optional)

---

## **FR30: Short Term Fuel Trim Analysis**
**Description:** Analyze short term fuel trim values to identify abnormal conditions where fuel trim exceeds ±10%.

**Implementation Details:**
- **Analyzer Class**: `FuelTrimAnalyzer` in `analysis/fuelTrimAnalyzer.js`
- **Column Detection Algorithm**:
  - Short Term Fuel Trim: "Fuel Trim - Short Term (%)", "Short Term Fuel Trim", "STFT (%)", "STFT", etc. (12+ variations)
  - Multi-stage matching: exact → case-insensitive → partial → keyword-based
- **Abnormal Threshold**: `abnormalThreshold = 10.0%` (values exceeding ±10% are considered abnormal)
- **Event Classification**:
  - Positive trim (>+10%): Adding fuel (rich condition, ECU trying to lean out)
  - Negative trim (<-10%): Removing fuel (lean condition, ECU trying to enrich)
  - Normal: Within ±10% range
- **Event Grouping**:
  - `groupingTimeWindow = 0.5 seconds` (500ms)
  - Groups events by type (positive, negative) separately
  - Most severe trim value (largest absolute) preserved in grouped event
  - Duration calculated for grouped events
- **Statistics Calculated**:
  - Average fuel trim (absolute value)
  - Maximum positive trim deviation
  - Maximum negative trim deviation
  - Percentage of time within target range (±10%)
  - Count of abnormal events (positive and negative)
- **Error Handling**:
  - Returns empty result structure if required column not found
  - Logs available columns to console
  - Shows UI warning with column detection info

**Acceptance Criteria:**
- Analyzer finds short term fuel trim column with flexible matching:
  - "Fuel Trim - Short Term (%)", "Short Term Fuel Trim", "STFT (%)", "STFT", etc.
- Identifies abnormal events when fuel trim > +10% (positive trim)
- Identifies abnormal events when fuel trim < -10% (negative trim)
- Determines "in target" range (within ±10% tolerance)
- Groups events within 0.5 seconds into single events
- Analysis runs automatically during file processing (at 67% progress)
- Handles missing or invalid fuel trim data gracefully
- Statistics display correctly formatted values with percentage symbols

---

## **FR31: Short Term Fuel Trim Statistics Display**
**Description:** Display summary statistics for short term fuel trim performance.

**Acceptance Criteria:**
- Displays average fuel trim value in percentage
- Displays maximum deviation (largest absolute value of positive or negative trim)
- Displays percentage of time fuel trim was within target range (±10%)
- Displays count of abnormal events (exceeding ±10%)
- All statistics are formatted with appropriate decimal places (2 decimal places for percentages)
- Statistics update when fuel trim tab is rendered
- Statistics display "0.0%" or "0" when no data is available

---

## **FR32: Short Term Fuel Trim Chart Visualization**
**Description:** Display interactive chart showing short term fuel trim values over time.

**Implementation Details:**
- **Short Term Fuel Trim Over Time Chart**:
  - Dataset 1: Short Term Fuel Trim line (blue, `rgb(0, 123, 255)`)
  - Dataset 2: Normal range upper limit (+10%) (gray, dashed)
  - Dataset 3: Normal range lower limit (-10%) (gray, dashed)
  - Dataset 4: Zero reference line (light gray, dashed)
  - Dataset 5: Throttle Position (gray, dashed, optional toggle, dual Y-axis)
  - Dataset 6: Positive trim events (>+10%) (red points, `pointRadius: 6`)
  - Dataset 7: Negative trim events (<-10%) (yellow points, `pointRadius: 6`)
- **Chart Options**: Same zoom/pan configuration as other tabs (synchronized within tab)
- **Gap Breaking**: Lines break at time gaps > 1 second
- **Data Smoothing**: Respects global data smoothing toggle
- **Throttle Toggle**: Optional throttle position overlay on chart (dual Y-axis, checkbox in chart header)
- **Dual Y-Axis**: Left axis for fuel trim (%), right axis for throttle (%) when throttle enabled

**Acceptance Criteria:**
- **Short Term Fuel Trim Over Time Chart:**
  - Displays fuel trim as continuous blue line
  - Shows normal range limits (±10%) as dashed gray lines
  - Shows zero reference line (light gray, dashed)
  - Optional throttle position overlay (gray, dashed) with dual Y-axis
  - Marks positive trim events (>+10%) with red points
  - Marks negative trim events (<-10%) with yellow points
- Chart uses time (seconds) as X-axis
- Chart supports zoom and pan functionality (synchronized within tab)
- Chart persists across tab switches
- Chart renders without errors for large datasets
- Chart is responsive and maintains aspect ratio
- Lines break at time gaps > 1 second
- Chart respects global data smoothing toggle
- Throttle toggle checkbox is visible in chart section header

---

## **FR33: Short Term Fuel Trim Events Detail Table**
**Description:** Display detailed fuel trim events in a sortable, filterable table.

**Acceptance Criteria:**
- Table displays columns:
  - Time (s) with duration for grouped events - formatted to 2 decimal places, duration to 3 decimal places
  - Fuel Trim (%) - formatted to 2 decimal places (shows max trim for grouped events)
  - RPM - integer format
  - Throttle (%) - formatted to 1 decimal place
  - Load (g/rev) - formatted to 2 decimal places
  - A/F Ratio (λ) - formatted to 3 decimal places, or "N/A" if not available
  - Event Type - color-coded badge (positive=red, negative=yellow)
- Table is sortable by clicking column headers
- Sort direction toggles (ascending/descending) on repeated clicks
- Sort indicators (↑/↓) appear in column headers
- Table updates when filters are applied
- Table shows only abnormal events (exceeding ±10%)
- Table displays grouped events with duration when events are grouped within time windows
- Table rows are clickable to zoom charts to event (FR26)

---

## **FR34: Short Term Fuel Trim Search and Filter**
**Description:** Search and filter fuel trim events by various criteria.

**Acceptance Criteria:**
- Search input filters events by:
  - Time value
  - Fuel trim value
  - RPM value
  - Throttle value
  - Event type (positive, negative)
- Event type dropdown filter with options:
  - "All Event Types" - shows all abnormal events
  - "Positive (>+10%)" - shows only positive trim events
  - "Negative (<-10%)" - shows only negative trim events
- Search is case-insensitive
- Filters work together (AND logic - both search and event type must match)
- Table updates in real-time as user types in search field
- Empty search shows all events matching event type filter
- Filter state persists when switching tabs and returning

---

## **FR35: Long Term Fuel Trim Analysis**
**Description:** Analyze long term fuel trim values to identify abnormal conditions where fuel trim exceeds ±5%.

**Implementation Details:**
- **Analyzer Class**: `LongTermFuelTrimAnalyzer` in `analysis/longTermFuelTrimAnalyzer.js`
- **Column Detection Algorithm**:
  - Long Term Fuel Trim: "Fuel Trim - Long Term (%)", "Long Term Fuel Trim", "LTFT (%)", "LTFT", etc. (12+ variations)
  - Multi-stage matching: exact → case-insensitive → partial → keyword-based
- **Abnormal Threshold**: `abnormalThreshold = 5.0%` (values exceeding ±5% are considered abnormal - stricter than short term)
- **Event Classification**:
  - Positive trim (>+5%): Adding fuel (rich condition, ECU trying to lean out)
  - Negative trim (<-5%): Removing fuel (lean condition, ECU trying to enrich)
  - Normal: Within ±5% range
- **Event Grouping**:
  - `groupingTimeWindow = 0.5 seconds` (500ms)
  - Groups events by type (positive, negative) separately
  - Most severe trim value (largest absolute) preserved in grouped event
  - Duration calculated for grouped events
- **Statistics Calculated**:
  - Average fuel trim (absolute value)
  - Maximum positive trim deviation
  - Maximum negative trim deviation
  - Percentage of time within target range (±5%)
  - Count of abnormal events (positive and negative)
- **Error Handling**:
  - Returns empty result structure if required column not found
  - Logs available columns to console
  - Shows UI warning with column detection info

**Acceptance Criteria:**
- Analyzer finds long term fuel trim column with flexible matching:
  - "Fuel Trim - Long Term (%)", "Long Term Fuel Trim", "LTFT (%)", "LTFT", etc.
- Identifies abnormal events when fuel trim > +5% (positive trim)
- Identifies abnormal events when fuel trim < -5% (negative trim)
- Determines "in target" range (within ±5% tolerance)
- Groups events within 0.5 seconds into single events
- Analysis runs automatically during file processing (at 68% progress)
- Handles missing or invalid fuel trim data gracefully
- Statistics display correctly formatted values with percentage symbols

---

## **FR36: Long Term Fuel Trim Statistics Display**
**Description:** Display summary statistics for long term fuel trim performance.

**Acceptance Criteria:**
- Displays average fuel trim value in percentage
- Displays maximum deviation (largest absolute value of positive or negative trim)
- Displays percentage of time fuel trim was within target range (±5%)
- Displays count of abnormal events (exceeding ±5%)
- All statistics are formatted with appropriate decimal places (2 decimal places for percentages)
- Statistics update when fuel trim tab is rendered
- Statistics display "0.0%" or "0" when no data is available

---

## **FR37: Long Term Fuel Trim Chart Visualization**
**Description:** Display interactive chart showing long term fuel trim values over time.

**Implementation Details:**
- **Long Term Fuel Trim Over Time Chart**:
  - Dataset 1: Long Term Fuel Trim line (blue, `rgb(0, 123, 255)`)
  - Dataset 2: Normal range upper limit (+5%) (gray, dashed)
  - Dataset 3: Normal range lower limit (-5%) (gray, dashed)
  - Dataset 4: Zero reference line (light gray, dashed)
  - Dataset 5: Throttle Position (gray, dashed, optional toggle, dual Y-axis)
  - Dataset 6: Positive trim events (>+5%) (red points, `pointRadius: 6`)
  - Dataset 7: Negative trim events (<-5%) (yellow points, `pointRadius: 6`)
- **Chart Options**: Same zoom/pan configuration as other tabs (synchronized within tab)
- **Gap Breaking**: Lines break at time gaps > 1 second
- **Data Smoothing**: Respects global data smoothing toggle
- **Throttle Toggle**: Optional throttle position overlay on chart (dual Y-axis, checkbox in chart header)
- **Dual Y-Axis**: Left axis for fuel trim (%), right axis for throttle (%) when throttle enabled

**Acceptance Criteria:**
- **Long Term Fuel Trim Over Time Chart:**
  - Displays fuel trim as continuous blue line
  - Shows normal range limits (±5%) as dashed gray lines
  - Shows zero reference line (light gray, dashed)
  - Optional throttle position overlay (gray, dashed) with dual Y-axis
  - Marks positive trim events (>+5%) with red points
  - Marks negative trim events (<-5%) with yellow points
- Chart uses time (seconds) as X-axis
- Chart supports zoom and pan functionality (synchronized within tab)
- Chart persists across tab switches
- Chart renders without errors for large datasets
- Chart is responsive and maintains aspect ratio
- Lines break at time gaps > 1 second
- Chart respects global data smoothing toggle
- Throttle toggle checkbox is visible in chart section header

---

## **FR38: Long Term Fuel Trim Events Detail Table**
**Description:** Display detailed fuel trim events in a sortable, filterable table.

**Acceptance Criteria:**
- Table displays columns:
  - Time (s) with duration for grouped events - formatted to 2 decimal places, duration to 3 decimal places
  - Fuel Trim (%) - formatted to 2 decimal places (shows max trim for grouped events)
  - RPM - integer format
  - Throttle (%) - formatted to 1 decimal place
  - Load (g/rev) - formatted to 2 decimal places
  - A/F Ratio (λ) - formatted to 3 decimal places, or "N/A" if not available
  - Event Type - color-coded badge (positive=red, negative=yellow)
- Table is sortable by clicking column headers
- Sort direction toggles (ascending/descending) on repeated clicks
- Sort indicators (↑/↓) appear in column headers
- Table updates when filters are applied
- Table shows only abnormal events (exceeding ±5%)
- Table displays grouped events with duration when events are grouped within time windows
- Table rows are clickable to zoom charts to event (FR26)

---

## **FR39: Long Term Fuel Trim Search and Filter**
**Description:** Search and filter fuel trim events by various criteria.

**Acceptance Criteria:**
- Search input filters events by:
  - Time value
  - Fuel trim value
  - RPM value
  - Throttle value
  - Event type (positive, negative)
- Event type dropdown filter with options:
  - "All Event Types" - shows all abnormal events
  - "Positive (>+5%)" - shows only positive trim events
  - "Negative (<-5%)" - shows only negative trim events
- Search is case-insensitive
- Filters work together (AND logic - both search and event type must match)
- Table updates in real-time as user types in search field
- Empty search shows all events matching event type filter
- Filter state persists when switching tabs and returning

---

## **FR40: Loading Overlays and Visual Feedback**
**Description:** Provide visual feedback during chart rendering and UI operations to indicate processing state.

**Implementation Details:**
- **Content Loading Overlay**:
  - Displayed during initial file processing (before Fragment rendering)
  - Full-screen overlay with ProgressBar/CircularProgressIndicator and "Processing log file..." message
  - Material Design dialog or CoordinatorLayout overlay
  - Semi-transparent background with Material Design elevation
  - Applied to entire Activity during file loading
  - Automatically hidden after file processing completes
- **Fragment Loading Overlay**:
  - Displayed per-Fragment during chart re-rendering operations
  - Shown when toggling features (smoothing, throttle, AFR units)
  - Fragment-specific overlay with ProgressBar and "Loading data..." message
  - Applied only to active Fragment content
  - Minimum display time: 300ms to ensure visibility
  - Uses `View.animate()` or `TransitionManager` for smooth transitions
- **Loading State Management**:
  - Fragment content gets loading state in ViewModel
  - Loading state applies opacity reduction via `View.setAlpha()`
  - Overlay displayed via FrameLayout with centered ProgressBar
  - Overlay hidden automatically after operation completes
  - Uses `LiveData<Boolean>` for loading state observation
- **Application Points**:
  - Global data smoothing toggle
  - Fragment-specific feature toggles (throttle position, AFR units)
  - Chart re-rendering operations
  - Fragment switching (during initial render)

**Acceptance Criteria:**
- Content loading overlay appears during file processing
- Fragment loading overlay appears during chart re-rendering operations
- Loading overlays show Material Design ProgressBar/CircularProgressIndicator and descriptive text
- Overlays are automatically hidden after operations complete
- Loading state applies visual feedback (opacity reduction) to content
- Minimum display time ensures overlays are visible (300ms)
- Overlays do not block user interactions after completion
- Loading state is properly cleaned up on errors
- Overlays follow Material Design guidelines (elevation, colors)

---

## **FR41: Log Score Aggregation and Navigation**
**Description:** Provide a Log Score overview tab that consolidates analyzer outputs into a single, filterable issue list with cross-tab navigation.

**Implementation Details:**
- **LogScoreFragment**:
  - Implemented as a dedicated Fragment/tab that observes `AnalysisViewModel.analysisBundle`
  - Uses `LogScoreViewModel` to cache aggregated issues and maintain filter/sort state across configuration changes
  - Layout contains statistic cards (MaterialCardView), filter controls, and a RecyclerView issue table
- **Issue Aggregation**:
  - `compileAllIssues()` merges cached results from Knock, Boost, AFR, Short Term Fuel Trim, and Long Term Fuel Trim analyzers
  - Short term trim events are gated by a `MaterialSwitch` labeled "Show Short Term Fuel Trim" (off by default)
  - Each aggregated issue stores: source tab identifier, event type, severity, formatted value, time, duration (if any), and auxiliary metadata for tooltips
  - Statistics cards surface total issues, critical issues, and per-source counts using the aggregated dataset
- **Filter Controls**:
  - Search input (`TextInputEditText`) filters by source, event type, severity, or formatted value text
  - Three dropdowns (`MaterialAutoCompleteTextView`) control Source (All, Knock, Boost, AFR, STFT, LTFT), Event Type (e.g., Detonation, Overboost, Lean, Rich), and Severity (All, Warning, Critical)
  - Short term trim toggle instantly adds/removes STFT events and recomputes statistics
  - All filters trigger `updateTable()` and `updateStatistics()` in the ViewModel and are applied with AND logic
- **Issue Table**:
  - RecyclerView with `IssueTableAdapter`, row layout includes severity chip, formatted values, tooltips, and stores `eventTime` / `eventDuration`
  - Column headers (Time, Source, Event Type, Severity, Value) are rendered as Material buttons above the table; tapping updates sort direction icon and reorders the in-memory list without re-fetching data
  - Rows display ripple feedback, support accessibility announcements, and expose content descriptions
- **Cross-Tab Navigation**:
  - Row taps call `LogScoreViewModel.onIssueSelected(issue)` which:
    - Instructs `BottomNavigationView` / `NavController` to switch to the originating analyzer tab
    - Posts a delayed command via `AnalysisViewModel` to invoke `zoomChartsToEvent(time, duration)` so charts focus on the related range (3-second buffer on each side)
  - Filter and sort state persist when switching tabs and returning to Log Score in the same session

**Acceptance Criteria:**
- After processing a log file, the Log Score tab automatically displays updated statistics and a populated issues table
- "Show Short Term Fuel Trim" switch exists, defaults to off, and immediately adds/removes STFT events plus updates statistics when toggled
- Source, Event Type, Severity, and Search filters can be combined; clearing a filter restores that dimension
- Column headers (Time, Source, Event Type, Severity, Value) are tappable to sort ascending/descending with visual indicators
- Table rows highlight on selection, show tooltips/content descriptions, and are tappable to jump to the related tab and zoom its charts (3-second buffer, respect event duration)
- Filter and sort selections persist while navigating to other tabs and back during the same session
- Accessibility services announce statistic card values and table row content

---

## Summary

This document contains 41 functional requirements for the Android application covering:
- File loading and parsing (FR1-FR2) - Android Storage Access Framework
- Knock detection and analysis (FR3-FR8) - RecyclerView tables, Material Design
- Progress tracking and data validation (FR9-FR10) - ProgressDialog, background processing
- UI responsiveness and Android integration (FR11-FR12) - Material Design, lifecycle management
- Fragment navigation and management (FR13-FR14, FR20-FR23) - Bottom navigation, ViewModels
- Boost control analysis (FR15-FR19) - MPAndroidChart integration
- Air/Fuel ratio analysis (FR24) - Touch-optimized charts
- Short Term Fuel Trim analysis (FR30-FR34) - Material Design components
- Long Term Fuel Trim analysis (FR35-FR39) - RecyclerView adapters
- Global data smoothing (FR25) - Material Design switches
- Tap-to-zoom on table rows (FR26) - RecyclerView click handlers
- Throttle position display (FR27) - Material Design toggles
- Chart gap breaking (FR28) - MPAndroidChart configuration
- Boost control data filtering (FR29) - Background processing
- Fragment-specific UI elements (FR23) - ViewBinding, Material Design
- Loading overlays and visual feedback (FR40) - Progress indicators, Material Design
- Log score aggregation and navigation (FR41) - cross-tab issue listing and deep linking

Each requirement includes detailed acceptance criteria and Android-specific implementation details to ensure proper implementation and testing. The document also includes framework decisions (Android SDK, Kotlin, Material Design), architecture overview (MVVM, Fragments, ViewModels), and technical specifications for Android developers.

