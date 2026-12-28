# Run from the chapter solution directory. No existing database is reused.
$ErrorActionPreference = 'Stop'
$legacy = 'DB_URL','DB_USER','DB_PASSWORD','TEST_DB_URL','TEST_DB_USER',
    'TEST_DB_PASSWORD','TEST_DB_DISPOSABLE','SPRING_DATASOURCE_URL',
    'SPRING_DATASOURCE_USERNAME','SPRING_DATASOURCE_PASSWORD','SPRING_LIQUIBASE_URL',
    'SPRING_LIQUIBASE_USER','SPRING_LIQUIBASE_PASSWORD','SPRING_APPLICATION_JSON'
foreach ($name in $legacy) {
    if (Test-Path "Env:$name") { throw "Clear $name in this test terminal first" }
}
if (-not (Test-Path '.\pom.xml')) { throw 'Run from a chapter solution directory' }
# Resolve the installed Maven command directly, not a custom mvn.bat shim.
$maven = (Get-Command mvn.cmd -CommandType Application -ErrorAction Stop | Select-Object -First 1).Source
function Invoke-RestartPhase([string]$phase) {
    $report = '.\target\surefire-reports\TEST-com.academy.order.RestartCheckpointTest.xml'
    if (Test-Path $report) { Remove-Item -LiteralPath $report }
    # Windows PowerShell 5.1 may promote redirected native stderr to errors.
    # Preserve diagnostic output, but use Maven's actual exit code as the gate.
    $previousPreference = $ErrorActionPreference
    $ErrorActionPreference = 'Continue'
    $PSNativeCommandUseErrorActionPreference = $false
    try {
        & $maven -B '-Dtest=RestartCheckpointTest' "-Dacademy.restart.phase=$phase" test 2>&1 | ForEach-Object { $_.ToString() }
        $exitCode = $LASTEXITCODE
    } finally {
        $ErrorActionPreference = $previousPreference
    }
    if ($exitCode -ne 0) { throw "Restart $phase phase failed (Maven exit $exitCode)" }
    if (-not (Test-Path $report)) { throw "Restart $phase phase produced no test report" }
    [xml]$result = Get-Content -LiteralPath $report -Raw
    $suite = $result.testsuite
    if ($suite.tests -ne '1' -or $suite.failures -ne '0' -or $suite.errors -ne '0' -or $suite.skipped -ne '0') {
        throw "Restart $phase phase did not pass exactly one test"
    }
    $marker = if ($phase -eq 'write') { 'restart checkpoint WRITE id=' } else { 'restart checkpoint READ unchanged id=' }
    if (-not (Get-Content -LiteralPath $report -Raw).Contains($marker)) {
        throw "Restart $phase phase did not report its checkpoint"
    }
}
$token = [guid]::NewGuid().ToString()
$password = [guid]::NewGuid().ToString('N') + [guid]::NewGuid().ToString('N')
$name = "academy-restart-$token"
$id = $null
function Wait-Fixture([string]$container) {
    for ($i = 0; $i -lt 60; $i++) {
        docker exec $container pg_isready -h 127.0.0.1 -U academy_restart -d academy_restart | Out-Null
        if ($LASTEXITCODE -eq 0) { return }
        Start-Sleep -Seconds 2
    }
    throw 'Isolated restart fixture not ready'
}
try {
    $id = docker run --detach --name $name --label "academy.test.lease=$token" `
        --publish '127.0.0.1::5432' --env 'POSTGRES_DB=academy_restart' `
        --env 'POSTGRES_USER=academy_restart' --env "POSTGRES_PASSWORD=$password" `
        postgres:17.12 postgres -c "academy.test_token=$token"
    if ($LASTEXITCODE -ne 0 -or $id -notmatch '^[a-f0-9]{64}$') {
        throw 'Could not create dedicated Docker fixture'
    }
    $env:ACADEMY_RESTART_CONTAINER = $id
    $env:ACADEMY_RESTART_TOKEN = $token
    $env:ACADEMY_RESTART_PASSWORD = $password
    Wait-Fixture $id
    Invoke-RestartPhase 'write'
    docker restart $id | Out-Null
    if ($LASTEXITCODE -ne 0) { throw 'Fixture restart failed' }
    Wait-Fixture $id
    # Separate Maven JVM, same verified fixture; do not mvn clean or clear data.
    Invoke-RestartPhase 'read'
    Write-Host 'Restart checkpoint complete'
} finally {
    Remove-Item Env:ACADEMY_RESTART_CONTAINER,Env:ACADEMY_RESTART_TOKEN,Env:ACADEMY_RESTART_PASSWORD -ErrorAction SilentlyContinue
    # Only remove the newly created container and its image-created anonymous volume.
    if ($id -and $id -match '^[a-f0-9]{64}$') {
        docker rm -f -v $id | Out-Null
        if ($LASTEXITCODE -ne 0) { Write-Warning "Could not remove dedicated fixture $id" }
    }
}
