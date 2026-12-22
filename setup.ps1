$ErrorActionPreference = 'Stop'
[Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12
$root = "$env:LOCALAPPDATA\IPMonitorTools"
New-Item $root -ItemType Directory -Force | Out-Null
function Install-Archive($name,$url) {
    $target = "$root\$name"
    Write-Host "Downloading $name from $url"
    $ProgressPreference = 'SilentlyContinue'
    Invoke-WebRequest -UseBasicParsing -Uri $url -OutFile "$target.zip"
    Expand-Archive -LiteralPath "$target.zip" -DestinationPath $target -Force
    Remove-Item -LiteralPath "$target.zip"
}
if (!(Get-Command node.exe -ErrorAction SilentlyContinue)) {
    $node = "$root\node\node-v22.16.0-win-x64"
    if (!(Test-Path "$node\node.exe")) {
        Install-Archive node 'https://nodejs.org/dist/v22.16.0/node-v22.16.0-win-x64.zip'
    }
    $env:Path = "$node;$env:Path"
}
if (!(Test-Path "$env:JAVA_HOME\bin\javac.exe")) {
    $jdk = Get-ChildItem "$root\jdk" -Filter javac.exe -Recurse -ErrorAction SilentlyContinue | Select-Object -First 1
    if (!$jdk) {
        Install-Archive jdk 'https://api.adoptium.net/v3/binary/latest/21/ga/windows/x64/jdk/hotspot/normal/eclipse'
        $jdk = Get-ChildItem "$root\jdk" -Filter javac.exe -Recurse | Select-Object -First 1
    }
    $env:JAVA_HOME = $jdk.Directory.Parent.FullName
}
if (!$env:ANDROID_HOME) { $env:ANDROID_HOME = $env:ANDROID_SDK_ROOT }
if (!$env:ANDROID_HOME) { $env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk" }
if (!(Test-Path $env:ANDROID_HOME)) { $env:ANDROID_HOME = "$root\sdk" }
$env:ANDROID_SDK_ROOT = $env:ANDROID_HOME
if (!(Test-Path "$env:ANDROID_HOME\platforms\android-35\android.jar") -or !(Test-Path "$env:ANDROID_HOME\build-tools\35.0.0\aapt.exe")) {
    $manager = "$root\tools\cmdline-tools\bin\sdkmanager.bat"
    if (!(Test-Path $manager)) {
        Install-Archive tools 'https://dl.google.com/android/repository/commandlinetools-win-11076708_latest.zip'
    }
    New-Item $env:ANDROID_HOME -ItemType Directory -Force | Out-Null
    & $manager "--sdk_root=$env:ANDROID_HOME" 'platforms;android-35' 'build-tools;35.0.0'
    if ($LASTEXITCODE) { throw 'SDK installation failed.' }
}
& node.exe build.cjs
exit $LASTEXITCODE
