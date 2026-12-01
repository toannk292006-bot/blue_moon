param(
    [ValidateSet('Demo', 'Build', 'Backend', 'Frontend')]
    [string]$Mode = 'Demo',
    [ValidateSet('H2', 'MySQL')]
    [string]$Database = 'H2'
)

$ErrorActionPreference = 'Stop'
$ProjectRoot = Split-Path -Parent $PSScriptRoot
$FrontendRoot = Join-Path $ProjectRoot 'Frontend'

if ($Mode -eq 'Demo') {
    # Open a separate, visible backend console so the user can stop it with Ctrl+C.
    Start-Process -FilePath 'powershell.exe' -WindowStyle Normal -ArgumentList @(
        '-NoExit', '-NoProfile', '-ExecutionPolicy', 'Bypass',
        '-File', ('"{0}"' -f $PSCommandPath), '-Mode', 'Backend', '-Database', $Database
    )
    $Mode = 'Frontend'
}

function Invoke-Checked {
    param([string]$Executable, [string[]]$CommandArguments)
    & $Executable @CommandArguments
    if ($LASTEXITCODE -ne 0) {
        throw "Lenh da dung voi ma loi $LASTEXITCODE. Xem thong bao o tren."
    }
}

function Find-JavaHome {
    $Candidates = [System.Collections.Generic.List[string]]::new()
    if ($env:JAVA_HOME) { $Candidates.Add($env:JAVA_HOME) }
    $Compiler = Get-Command javac.exe -ErrorAction SilentlyContinue
    if ($Compiler) { $Candidates.Add((Split-Path -Parent (Split-Path -Parent $Compiler.Source))) }
    foreach ($Vendor in @('Java', 'Eclipse Adoptium', 'Microsoft', 'Amazon Corretto')) {
        $VendorDirectory = Join-Path $env:ProgramFiles $Vendor
        if (Test-Path -LiteralPath $VendorDirectory) {
            foreach ($Directory in (Get-ChildItem -LiteralPath $VendorDirectory -Directory -ErrorAction SilentlyContinue | Sort-Object Name -Descending)) {
                $Candidates.Add($Directory.FullName)
            }
        }
    }
    foreach ($Candidate in ($Candidates | Select-Object -Unique)) {
        $JavaPath = Join-Path $Candidate 'bin\java.exe'
        $CompilerPath = Join-Path $Candidate 'bin\javac.exe'
        if ((Test-Path -LiteralPath $JavaPath) -and (Test-Path -LiteralPath $CompilerPath)) {
            $VersionText = (& $CompilerPath -version 2>&1 | Out-String)
            if ($LASTEXITCODE -eq 0 -and $VersionText -match 'javac\s+(\d+)' -and [int]$Matches[1] -ge 17) {
                return $Candidate
            }
        }
    }
    throw 'Can cai JDK 17 tro len. Dat JAVA_HOME den thu muc JDK, sau do chay lai.'
}

function Find-Npm {
    $NpmCommand = Get-Command npm.cmd -ErrorAction SilentlyContinue
    if ($NpmCommand) { return $NpmCommand.Source }
    $StandardNpm = Join-Path $env:ProgramFiles 'nodejs\npm.cmd'
    if (Test-Path -LiteralPath $StandardNpm) {
        $env:PATH = (Split-Path -Parent $StandardNpm) + ';' + $env:PATH
        return $StandardNpm
    }
    throw 'Can cai Node.js 22.12+ (kem npm). Sau khi cai, mo lai cua so lenh.'
}

Push-Location $ProjectRoot
try {
    if ($Mode -ne 'Frontend') {
        $env:JAVA_HOME = Find-JavaHome
        $env:PATH = (Join-Path $env:JAVA_HOME 'bin') + ';' + $env:PATH
        Write-Host "JDK: $env:JAVA_HOME"
    }
    if ($Mode -ne 'Backend') {
        $NpmExecutable = Find-Npm
        Set-Location $FrontendRoot
        if (-not (Test-Path -LiteralPath (Join-Path $FrontendRoot 'node_modules'))) {
            Write-Host 'Dang cai thu vien giao dien (lan dau can Internet)...'
            if (Test-Path -LiteralPath (Join-Path $FrontendRoot 'package-lock.json')) {
                Invoke-Checked $NpmExecutable @('ci')
            } else {
                Invoke-Checked $NpmExecutable @('install')
            }
        }
        if ($Mode -eq 'Frontend') {
            Write-Host 'Giao dien: http://127.0.0.1:5173. Backend can chay o cong 8080.'
            Invoke-Checked $NpmExecutable @('run', 'dev')
            exit 0
        }
        Write-Host 'Dang dong goi giao dien...'
        Invoke-Checked $NpmExecutable @('run', 'build')
    }

    if ($Database -eq 'MySQL') {
        if (-not $env:DB_URL) { $env:DB_URL = 'jdbc:mysql://127.0.0.1:3306/bluemoon_db?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Asia/Ho_Chi_Minh' }
        if (-not $env:DB_USER) { $env:DB_USER = 'bluemoon' }
        if (-not $env:DB_PASSWORD) { $env:DB_PASSWORD = 'bluemoon_local' }
    } else {
        $env:DB_URL = 'jdbc:h2:file:./data/bluemoon;MODE=MySQL;DATABASE_TO_LOWER=TRUE'
        $env:DB_USER = 'sa'
        $env:DB_PASSWORD = ''
    }

    Set-Location (Join-Path $ProjectRoot 'Backend')
    $MavenWrapper = Join-Path (Get-Location) 'mvnw.cmd'
    if (-not (Test-Path -LiteralPath $MavenWrapper)) { throw 'Khong tim thay Backend\mvnw.cmd.' }
    if ($Mode -eq 'Backend') {
        Write-Host "Backend: http://127.0.0.1:8080 | Database: $Database"
        Invoke-Checked $MavenWrapper @('spring-boot:run')
    } else {
        Write-Host 'Dang dong goi backend (lan dau can Internet de tai thu vien)...'
        Invoke-Checked $MavenWrapper @('clean', 'verify')
        $JarPath = Join-Path (Get-Location) 'target\bluemoon-1.0.0.jar'
        Write-Host "Backend: $JarPath"
        Write-Host "Frontend: $(Join-Path $FrontendRoot 'dist')"
    }
} catch {
    Write-Host "LOI: $($_.Exception.Message)" -ForegroundColor Red
    exit 1
} finally {
    Pop-Location
}
