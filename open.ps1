$ErrorActionPreference = 'Stop'
Set-Location $PSScriptRoot
$url = 'http://127.0.0.1:8766/'
function Test-CrmReady {
    try { return (Invoke-WebRequest -UseBasicParsing -Uri ($url+'api/session') -TimeoutSec 2).StatusCode -eq 200 }
    catch { return $false }
}
if (!(Test-CrmReady)) {
    $java = (Get-ChildItem "$HOME\.vscode\extensions\redhat.java-*\jre\*\bin\java.exe" -ErrorAction SilentlyContinue | Select-Object -Last 1).FullName
    if (!$java) { $java = 'java.exe' }
    $server = Start-Process -WindowStyle Hidden -FilePath $java -ArgumentList '-jar backend/target/sales-1.0.jar --spring.profiles.active=demo' -WorkingDirectory $PSScriptRoot -RedirectStandardOutput "$PSScriptRoot\backend\demo.log" -PassThru -RedirectStandardError "$PSScriptRoot\backend\startup.log"
    for ($i=0; $i -lt 30; $i++) {
        if (Test-CrmReady) { break }
        if ($server.HasExited) { throw (Get-Content backend/startup.log -Raw) }
        Start-Sleep -Milliseconds 400
    }
}
if (!(Test-CrmReady)) { throw 'Java did not start. Check backend/startup.log' }
if (!$args.Contains('-CheckOnly')) { Start-Process $url }

