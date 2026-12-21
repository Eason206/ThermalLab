# ThermalLab

简体中文 · [English](README.en.md)

ThermalLab 是一款用于智能手机热实验的离线 Android 应用。当前版本提供基于 Jetpack Compose 和 Miuix 的仪表盘，以及传感器发现与诊断功能。点击顶部的「English」或「中文」可离线切换语言，选择会保存在本机。在「实验」分组点击「环境温度」可输入实测值。

应用在前台预览可用读数。前台服务持续记录、实验数据存储、实验阶段控制、热平衡分析和 CSV 导出属于后续开发阶段。

## 构建与测试

在 Android Studio 中打开工程，或使用 JDK 17 及以上版本，安装 Android SDK Platform 36 和 Build Tools 36.0.0。项目内置 Gradle Wrapper，固定使用 Gradle 8.13。

```sh
./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
```

调试 APK 位于 `app/build/outputs/apk/debug/app-debug.apk`。应用支持 Android 10 及以上版本，无需申请运行时权限。AndroidX 为动态广播接收器兼容性声明了仅限应用自身签名的权限。

## 传感器读数

- **电池温度、电压与电量**来自 `ACTION_BATTERY_CHANGED`。温度原始值以 0.1 °C 为单位，电压原始值以 mV 为单位，电量以当前值和满量程表示。界面上的时间表示应用接收广播的时刻。此接口不提供传感器实际测量时间。 [BatteryManager API](https://developer.android.com/reference/android/os/BatteryManager) · [Android HealthInfo 单位](https://android.googlesource.com/platform/hardware/interfaces/+/refs/heads/main/health/aidl/android/hardware/health/HealthInfo.aidl)
- **温度更新状态**初始为「尚未确认更新」。观察到数值变化后，若按单调时钟计时，两分钟内未再次变化，应用会标记「读数可能已过时」。稳定温度和传感器读数分辨率也可能造成这一现象。预览曲线仅绘制观测点，不做插值。
- **sysfs 备用源**可在「传感器」中搜索。应用在 `/sys/class/power_supply` 下寻找声明 `type=Battery` 的节点，并读取 `temp` 属性。候选源须通过合理性检查并出现读数变化。如果 Android 提供参考值，候选源至少有一次读数与参考值相差不超过 2 °C。这个比对仅用于筛选，传感器校准和来源独立性需要单独验证。手动选定的备用源可在 Android 读数过时或缺失时用于预览。已有 Root 权限的设备可在授权后使用只读 `su` 扫描。 [Linux 电源供应 ABI](https://docs.kernel.org/admin-guide/abi-testing.html)
- **瞬时电流**从 µA 换算为 mA，保留设备返回的符号。Android API 约定正值表示充电，负值表示放电。 [BatteryManager 电流属性](https://developer.android.com/reference/android/os/BatteryManager#BATTERY_PROPERTY_CURRENT_NOW)
- **CPU 使用率与频率**取决于系统权限。使用率由两次 `/proc/stat` 汇总计数计算。频率显示可读 CPU 策略中 `cpuinfo_cur_freq` 的最高实测值，诊断页显示读取覆盖范围。 [Linux CPUFreq 文档](https://docs.kernel.org/admin-guide/pm/cpufreq.html)
- **采样与热状态**在前台约每五秒刷新一次可用传感器，并在内存中保留每次观测的系统时间和单调时间。Android 热状态达到「中等」及以上时，应用提示停止外部负载。 [PowerManager 热状态](https://developer.android.com/reference/android/os/PowerManager#getCurrentThermalStatus())

## Redmi Note 13 Pro+ 真机验证

测试设备为 Redmi Note 13 Pro+（23090RA98C，代号 zircon），系统为 HyperOS OS4.0.3.0.XPTCNXM 和 Android 17。中英切换、界面重建后保留语言、输入环境温度和普通权限传感器扫描均已通过真机测试。

电池温度广播曾从 33.7 °C 更新至 32.9 °C。随后 Battery Service 已报告 32.4 °C，应用显示的仍是上一次收到的 32.9 °C，并标记为「读数可能已过时」。此系统版本下，普通应用权限无法通过 sysfs 读取电池节点。Root 备用源尚未完成真机验证。

在所有外部电源均断开、Battery Service 报告放电时，应用曾显示 +243 mA。应用保留设备返回的符号。用该数值判断充放电方向前，应先验证设备实际使用的符号约定。

连接设备后，可运行以下命令复测界面和普通权限扫描。

```sh
./gradlew :app:connectedDebugAndroidTest
```

进一步核对传感器时，可以执行以下步骤。

1. 安装调试 APK，打开「传感器」，记录 HyperOS 版本、Android 温度原始值、接收时间和上次变化时间。观察日常使用和待机时的读数变化，并检查平坦读数在两分钟后是否被标记。
2. 用 `adb shell dumpsys battery` 核对 Android 电池读数。分别检查接通和断开电源时的电流，确认 CPU 使用率和频率显示可用值或明确标记为不可用。ADB shell 和应用的权限可能不同。
3. 如果温度在环境明显变化时仍过时或缺失，点「使用应用权限扫描」。检查候选源的路径、类型、原始值、单位及多次读取表现。仅在设备已有 Root 且普通权限不足时尝试 Root 扫描。确认备用源过时或失去访问权限时，预览会切回 Android 数据源。
4. 检查浅色和深色模式的可读性、重新打开应用后的预览恢复，以及传感器不可用时的诊断信息。
