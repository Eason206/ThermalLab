# ThermalLab

[简体中文](README.md) · English

ThermalLab is an offline Android instrument for smartphone thermal experiments. This first stage contains the Jetpack Compose dashboard and sensor discovery. The dashboard uses the Miuix system theme, large app bar, grouped measurement rows, and dialogs. The top bar switches between English and Simplified Chinese. The choice is stored locally and both languages are packaged for offline use. Tap the ambient temperature row in the experiment group to enter a reading. The dashboard previews readings while visible. The foreground logger, experiment storage and phase controls, equilibrium analysis, and CSV export are future stages.

## Build

Open the project in Android Studio or use JDK 17 or newer with Android SDK Platform 36 and Build Tools 36.0.0. The included Gradle wrapper pins Gradle 8.13.

```sh
./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
```

The debug APK is at `app/build/outputs/apk/debug/app-debug.apk`. The app supports Android 10 and later and requests no runtime permissions. AndroidX adds an app-scoped signature permission for dynamic receiver compatibility.

## Sensor behavior

- Temperature, voltage, and level come from `ACTION_BATTERY_CHANGED`. Temperature is in tenths of a degree Celsius, voltage in millivolts, and level is a level/scale pair. Receipt time is when the app observed the broadcast. Android does not report the underlying sensor measurement time through this interface. [BatteryManager API](https://developer.android.com/reference/android/os/BatteryManager), [Android HealthInfo units](https://android.googlesource.com/platform/hardware/interfaces/+/refs/heads/main/health/aidl/android/hardware/health/HealthInfo.aidl)
- Temperature freshness starts unverified. A change confirms that the source has updated at least once, and the app flags it as possibly stale after two monotonic minutes without another change. A stable, quantized thermometer can also show the same value for that long. The preview chart shows observed temperatures as points, with no interpolation.
- In **Sensors**, a sysfs scan searches `/sys/class/power_supply` for entries that declare `type=Battery`. It probes the documented `temp` attribute, rejects implausible values, and requires a change before a candidate becomes eligible. If an Android reference is present, a candidate must also have agreed within 2 °C at least once. Agreement is a screening check. It does not establish calibration or independence. The manually selected candidate can supply the preview while the Android reading is stale or missing. An optional read-only scan uses an existing, user-approved `su` installation. [Linux power-supply ABI](https://docs.kernel.org/admin-guide/abi-testing.html)
- Instantaneous current is converted from µA to mA without changing its sign. Android defines positive current as charging and negative current as discharging. [BatteryManager API](https://developer.android.com/reference/android/os/BatteryManager#BATTERY_PROPERTY_CURRENT_NOW)
- CPU utilization uses consecutive aggregate `/proc/stat` counters when readable. CPU frequency shows the highest measured `cpuinfo_cur_freq` among readable policies, with coverage in diagnostics. Android may restrict either source. [Linux CPUFreq documentation](https://docs.kernel.org/admin-guide/pm/cpufreq.html)
- The dashboard reads available sensors approximately every five seconds in the foreground and records each observation's wall-clock and monotonic time in memory. It displays Android's thermal status and prompts the user to stop an external workload at moderate status or higher. [PowerManager thermal status](https://developer.android.com/reference/android/os/PowerManager#getCurrentThermalStatus())

## Redmi Note 13 Pro+ verification

Verified on the Redmi Note 13 Pro+ (23090RA98C, zircon) with HyperOS OS4.0.3.0.XPTCNXM and Android 17. On-device tests passed for switching both languages, retaining the language across activity recreation, entering an ambient temperature, and scanning for sensors with ordinary app permissions. The battery broadcast changed from 33.7 °C to 32.9 °C, then the dashboard flagged the last reading as possibly stale while Battery Service reported 32.4 °C. This observed lag rules out treating preview polling as a guarantee of fresh temperature values. The normal application could not access readable battery entries through sysfs on this build. Root-assisted acquisition remains unverified.

On this build, ThermalLab displayed +243 mA while Battery Service reported discharging with all external power sources disconnected. ThermalLab keeps the supplied current sign. Confirm the device's sign behavior before using this value to distinguish charging from discharging.

Reproduce the dashboard and unprivileged discovery checks on a connected device with `./gradlew :app:connectedDebugAndroidTest`. To investigate sensor access further:

1. Install the debug APK on the authorized Redmi. Open **Sensors** and record the HyperOS build, Android temperature raw value, receipt time, and last-change time. Observe it during ordinary phone use and subsequent idle operation. Check whether the raw value and last-change time respond over time and whether a flat series is flagged after two minutes.
2. Compare Android's raw battery readings with `adb shell dumpsys battery`. Check current while charging and unplugged. Check CPU frequency and utilization for accessible values or explicit unavailability. ADB shell access can differ from app access.
3. If Android temperature is stale or missing during a visible change in conditions, run **Scan with app access**. Check each reported path, declared type, raw value, temperature units, and behavior across repeated observations. Use the existing-root scan only if the handset already has root access and app access is insufficient. Verify that losing access or observing a stale fallback returns the dashboard to the Android source.
4. Confirm light and dark mode readability, foreground preview recovery after leaving the app, and meaningful diagnostics when readings are unavailable.
