# BlinkMorse

> **Development of BlinkMorse: An Android-Based Eye-Blink Communication System with Adaptive Morse Decoding**

An Android assistive communication application that translates intentional eye blinks into real-time text and speech using Morse code. Built with Kotlin, Jetpack Compose, CameraX, and Google MediaPipe Face Landmarker.

## Features

- **Real-Time Blink Detection:** Tracks facial landmarks via CameraX and MediaPipe (`face_landmarker.task`) to compute Eye Aspect Ratio (EAR) in real time.
- **Adaptive Blink Calibration:** Dynamically calibrates and adjusts short (dot `.`) and long (dash `-`) blink duration thresholds per user, persisting calibration baselines in `SharedPreferences`.
- **Morse Code & Quick Mode Decoding:** Converts dot/dash sequences into alphanumeric characters, punctuation, control commands (such as Backspace), and preset Quick Mode phrases.
- **HUD & Modular Interface:** Features a custom Heads-Up Display (`HudComponents`) alongside dedicated Intro, Main, Menu, and Help panels.
- **Session Logging & Export:** Records blink durations, EAR metrics, and decoded output (`SessionLogger`) with file export support via `FileProvider`.

## Tech Stack

- **Language:** Kotlin
- **UI Framework:** Jetpack Compose (Material 3)
- **Computer Vision:** Google MediaPipe Tasks Vision (`FaceLandmarker`)
- **Camera:** AndroidX CameraX
- **Concurrency:** Kotlin Coroutines
- **Minimum SDK:** API 26 (Android 8.0) | **Target SDK:** API 36

## Project Structure

```text
app/src/main/
├── assets/
│   └── face_landmarker.task        # MediaPipe Face Landmarker model
├── java/com/example/blinkmorse/
│   ├── MainActivity.kt             # App entry point, camera pipeline & state coordination
│   ├── FaceLandmarkDetector.kt     # CameraX ImageProxy processing with MediaPipe
│   ├── EarCalculator.kt            # Eye Aspect Ratio (EAR) calculation from eye landmarks
│   ├── BlinkDetector.kt            # Blink state machine and duration measurement
│   ├── AdaptiveThreshold.kt        # Dynamic dot/dash threshold calibration & persistence
│   ├── MorseDecoder.kt             # Morse code & Quick Mode mapping and timing logic
│   ├── SessionLogger.kt            # Telemetry logging and session CSV/log export
│   ├── HudComponents.kt            # Custom HUD overlays and visual indicators
│   ├── IntroPanelScreen.kt         # Onboarding / intro view
│   ├── MainPanelScreen.kt          # Primary live camera & decoded text interface
│   ├── MenuPanelScreen.kt          # Settings, calibration, and data management controls
│   └── HelpPanelScreen.kt          # Morse reference and usage instructions
└── res/                            # Layouts, drawables, themes, and FileProvider paths
```

## Getting Started

### Prerequisites

- Android Studio (Ladybug or newer recommended)
- JDK 11+
- Physical Android device with a front-facing camera (API 26+)

### Installation

1. Clone the `purplepew/blinkmorseapp` repository from GitHub.
2. Open the project in Android Studio and let Gradle sync dependencies.
3. Connect an Android device via USB (or wireless debugging) and run the `app` configuration.
4. Grant **Camera** permission when prompted and complete the initial blink calibration for best accuracy.

## How It Works

1. **Landmark Extraction:** `FaceLandmarkDetector` processes front-camera frames and extracts 6 landmark coordinates per eye.
2. **EAR Computation:** `EarCalculator` computes the average Eye Aspect Ratio across both eyes to detect eye closure reliably.
3. **Blink Classification:** `BlinkDetector` measures how long the eyes remain closed, and `AdaptiveThreshold` classifies the blink as a dot (`.`) or dash (`-`) based on the user's calibrated baseline.
4. **Character Decoding:** `MorseDecoder` buffers symbols and resolves them into letters, numbers, or actions after inter-character pauses.

## Research & Proponents

- **Research Title:** Development of BlinkMorse: An Android-Based Eye-Blink Communication System with Adaptive Morse Decoding
- **Program:** Bachelor of Science in Computer Science (Undergraduate Capstone Project)
- **Institution:** Cavite State University–CCAT Campus, Rosario, Cavite
- **Proponents:**
  - John Lloyd B. Montejo
  - Rose Ann R. Regondola
  - Roy Jhones U. Sanchez
