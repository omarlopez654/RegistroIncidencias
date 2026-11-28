$ErrorActionPreference = "Stop"
$projectRoot = Split-Path -Parent $MyInvocation.MyCommand.Path
$apkPaths = @(
    (Join-Path $projectRoot "app\build\outputs\apk\debug\app-debug.apk"),
    (Join-Path $projectRoot "app\build\outputs\apk\release\app-release.apk")
)

foreach ($apkPath in $apkPaths) {
    if (-not (Test-Path $apkPath)) {
        throw "No se encontró el APK: $apkPath"
    }

    $bytes = (Get-Item $apkPath).Length
    $megabytes = $bytes / 1000000.0
    "{0}: {1:N6} MB ({2} bytes)" -f (Split-Path $apkPath -Leaf), $megabytes, $bytes
}
