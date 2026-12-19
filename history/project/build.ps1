param([string]$OutDir = "$PSScriptRoot\..\build", [string]$XposedJar="")
$ErrorActionPreference='Stop'
$env:JAVA_TOOL_OPTIONS='-Dfile.encoding=UTF-8'
$bt=Join-Path $env:ANDROID_HOME 'build-tools\34.0.0'
$android=Join-Path $env:ANDROID_HOME 'platforms\android-34\android.jar'
if (!$XposedJar) {
  $XposedJar=(Get-ChildItem "$env:USERPROFILE\.gradle\caches\modules-2\files-2.1\de.robv.android.xposed\api\82" -Filter api-82.jar -Recurse | Select-Object -First 1).FullName
}
function Confirm-ToolSuccess { if ($LASTEXITCODE -ne 0) { throw "Build step failed ($LASTEXITCODE)." } }
New-Item -Path $OutDir -ItemType Directory -Force | Out-Null
$dest=(Resolve-Path $OutDir).Path
$build=Join-Path $dest ("build-"+[Guid]::NewGuid().ToString("N").Substring(0,8))
New-Item -ItemType Directory -Path $build,"$build\classes","$build\dex" | Out-Null
Copy-Item $XposedJar "$build\api-82.jar"
Push-Location $PSScriptRoot
try {
 & "$bt\aapt2.exe" compile --dir res -o "$build\res.zip"
 Confirm-ToolSuccess
 & "$bt\aapt2.exe" link -o "$build\app.apk" --manifest AndroidManifest.xml -I $android -A assets "$build\res.zip"
 Confirm-ToolSuccess
 $sources=Get-ChildItem src -Recurse -Filter '*.java' | Select-Object -ExpandProperty FullName
 & javac -encoding UTF-8 -source 8 -target 8 -Xlint:-options -classpath "$android;$build\api-82.jar" -d "$build\classes" $sources
 Confirm-ToolSuccess
 & jar cf "$build\all.jar" -C "$build\classes" .
 Confirm-ToolSuccess
 & java -cp "$bt\lib\d8.jar" com.android.tools.r8.D8 --min-api 30 --release --lib $android --classpath "$build\api-82.jar" --output "$build\dex" "$build\all.jar"
 Confirm-ToolSuccess
 & jar uf "$build\app.apk" -C "$build\dex" classes.dex
 Confirm-ToolSuccess
 & "$bt\zipalign.exe" -f 4 "$build\app.apk" "$build\aligned.apk"
 Confirm-ToolSuccess
 $store="$dest\local.p12"
 $passfile="$dest\signing.local"
 if (!(Test-Path -LiteralPath $store)) {
    [Guid]::NewGuid().ToString('N') | Set-Content -LiteralPath $passfile -Encoding ascii
    & keytool -genkeypair -keystore $store -alias bridge -storetype PKCS12 -storepass:file $passfile -keyalg RSA -keysize 2048 -validity 7300 -dname 'CN=Command Bridge Local'
    Confirm-ToolSuccess
 }
 & java -jar "$bt\lib\apksigner.jar" sign --ks $store --ks-pass "file:$passfile" --out "$dest\CommandBridge.apk" "$build\aligned.apk"
 Confirm-ToolSuccess
 & java -jar "$bt\lib\apksigner.jar" verify --verbose "$dest\CommandBridge.apk"
 Confirm-ToolSuccess
} finally { Pop-Location }


