# Start the project-local research emulator. Add -no-window for headless use.
$taskEmulatorRoot = Join-Path $PSScriptRoot '.gradle'
$env:ANDROID_HOME = Join-Path $taskEmulatorRoot 'emulator-sdk'
$env:ANDROID_SDK_ROOT = $env:ANDROID_HOME
$env:ANDROID_AVD_HOME = Join-Path $taskEmulatorRoot 'emulator-avd'
& (Join-Path $env:ANDROID_HOME 'emulator/emulator.exe') -avd DermaScan_API35 @args
