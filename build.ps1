Set-Location $PSScriptRoot
$local=(Get-ChildItem "$HOME\.vscode\extensions\redhat.java-*\jre\*\bin\javac.exe" -ErrorAction SilentlyContinue | Select-Object -Last 1)
if($local){$env:JAVA_HOME=$local.Directory.Parent.FullName}
$maven='.tools\apache-maven-3.9.11\bin\mvn.cmd'
if(!(Test-Path $maven)){$maven='mvn.cmd'}
& $maven -B -ntp -f backend/pom.xml package
exit $LASTEXITCODE
