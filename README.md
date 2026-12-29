# Aluminap

[![License: MIT](https://img.shields.io/badge/License-MIT-blue.svg)](LICENSE)
[![Platform](https://img.shields.io/badge/Platform-Android-3DDC84.svg)](https://developer.android.com/)
[![Status](https://img.shields.io/badge/Status-Active%20Development-brightgreen.svg)](#roadmap)

A minimalist Android alarm app designed for gentler mornings—waking you with gradual screen illumination, ambient audio, or both instead of harsh, sudden alarms.

> **Recruiter / Reviewer Note:** Built as an independent Android project demonstrating mobile UI state management, hardware/sensor integration (display brightness, camera torch, haptics, and audio), and release distribution. Replace any bracketed placeholders below with your exact stack and repository metadata before publishing.

## Table of Contents

- [Overview](#overview)
- [Features](#features)
- [Roadmap](#roadmap)
- [Installation](#installation)
  - [Direct APK Install](#direct-apk-install)
  - [Build from Source](#build-from-source)
- [Architecture & Tech Stack](#architecture--tech-stack)
- [Permissions & Hardware Considerations](#permissions--hardware-considerations)
- [Contributing](#contributing)
- [License](#license)

## Overview

Traditional alarms rely on abrupt volume spikes that can make waking up jarring. **Aluminap** lets you configure an alarm around ambiance—starting with customizable phone-light ramp-ups and expanding into layered light-and-sound wake routines.

## Features

- **Custom Light Color:** Pick the screen hue used during wake-up illumination.
- **Configurable Lead Time:** Choose when the display begins brightening relative to the target alarm time.
- **Optional Flashlight Support:** Toggle the device torch/flashlight to complement screen brightness.
- **Targeted Vibration:** Enable haptic vibration at the scheduled alarm time.

## Roadmap

- **Alarm Modes:** Explicit per-alarm selection for **light only**, **sound only**, or **light + sound**.
- **Audio Library:** Built-in ambient soundscapes plus local `.mp3` selection from device storage.
- **UX & Reliability Polish:** Gradual volume fade-ins, Do-Not-Disturb handling, and automated instrumentation tests.

## Installation

### Direct APK Install

1. Download the latest release APK from [Releases](../../releases) or [this APK link](REPLACE_WITH_APK_DOWNLOAD_URL).
2. On your Android device, open the file and allow installation from unknown sources for your browser/file manager if prompted.
3. Launch **Aluminap** and grant the requested alarm, display, and hardware permissions.

> **Security Note:** Sideloaded APKs outside Google Play trigger Android security prompts. Verify the file checksum (`sha256sum`) if you publish release hashes.

### Build from Source

1. Clone the repository:
   ```bash
   git clone [https://github.com/](https://github.com/)<your-username>/Android-Alarm-App.git
   cd Android-Alarm-App
