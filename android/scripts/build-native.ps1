param(
    [string]$NdkPath = "",
    [string]$ApiLevel = "26"
)
$ErrorActionPreference = "Stop"
$core = Join-Path $PSScriptRoot "..\core"
$jni = Join-Path $PSScriptRoot "..\app\src\main\jniLibs"

if (-not $NdkPath) {
    $sdk = $env:ANDROID_HOME
    if (-not $sdk) { $sdk = $env:ANDROID_SDK_ROOT }
    if (-not $sdk) {
        $localProps = Join-Path $PSScriptRoot "..\local.properties"
        if (Test-Path $localProps) {
            $line = Get-Content $localProps | Where-Object { $_ -match "^sdk\.dir=" } | Select-Object -First 1
            if ($line) { $sdk = $line.Substring(8).Replace("\\", "\") }
        }
    }
    if (-not $sdk) { throw "Android SDK not found. Pass -NdkPath or set ANDROID_HOME." }
    $ndkDir = Join-Path $sdk "ndk"
    if (-not (Test-Path $ndkDir)) { throw "No NDK installed under $ndkDir" }
    $NdkPath = (Get-ChildItem $ndkDir -Directory | Sort-Object Name -Descending | Select-Object -First 1).FullName
}

$bin = Join-Path $NdkPath "toolchains\llvm\prebuilt\windows-x86_64\bin"
if (-not (Test-Path $bin)) { throw "NDK LLVM toolchain not found at $bin" }
$llvmAr = Join-Path $bin "llvm-ar.exe"

$targets = @(
    @{ Triple = "aarch64-linux-android"; Abi = "arm64-v8a"; Clang = "aarch64-linux-android$ApiLevel-clang.cmd"; Upper = "AARCH64_LINUX_ANDROID" },
    @{ Triple = "x86_64-linux-android";  Abi = "x86_64";      Clang = "x86_64-linux-android$ApiLevel-clang.cmd";  Upper = "X86_64_LINUX_ANDROID" }
)

Push-Location $core
try {
    foreach ($t in $targets) {
        $clang = Join-Path $bin $t.Clang
        if (-not (Test-Path $clang)) { throw "Clang wrapper missing: $clang" }
        $linkerVar = "CARGO_TARGET_$($t.Upper)_LINKER"
        $ccVar = "CC_$($t.Triple.Replace('-', '_'))"
        $arVar = "AR_$($t.Triple.Replace('-', '_'))"
        Set-Item -Path "Env:$linkerVar" -Value $clang
        Set-Item -Path "Env:$ccVar" -Value $clang
        Set-Item -Path "Env:$arVar" -Value $llvmAr
        cargo build --release --target $t.Triple
        if ($LASTEXITCODE -ne 0) { throw "cargo build failed for $($t.Triple)" }
        $so = Join-Path $core "target\$($t.Triple)\release\libsayfill_core.so"
        if (-not (Test-Path $so)) { throw "Missing output $so" }
        $destDir = Join-Path $jni $t.Abi
        New-Item -ItemType Directory -Force -Path $destDir | Out-Null
        Copy-Item $so (Join-Path $destDir "libsayfill_core.so") -Force
        Write-Host "Staged $($t.Abi)/libsayfill_core.so"
    }
} finally {
    Pop-Location
}
