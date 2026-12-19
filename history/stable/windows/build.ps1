param([string]$Output="$PSScriptRoot\CommandBridge.exe")
& "$env:WINDIR\Microsoft.NET\Framework64\v4.0.30319\csc.exe" /nologo /target:winexe /optimize+ /out:$Output "$PSScriptRoot\CommandBridge.cs"
if ($LASTEXITCODE -ne 0) { throw "Build failed" }
