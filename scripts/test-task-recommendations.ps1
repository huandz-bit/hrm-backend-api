param(
    [string]$ApiBase = 'http://127.0.0.1:8080/api',
    [string]$Psql = 'C:/Program Files/PostgreSQL/18/bin/psql.exe',
    [string]$Database = 'hrm_db',
    [string]$ResultPath = (Join-Path $PSScriptRoot '../target/recommendation-test-results.json')
)
$ErrorActionPreference = 'Stop'
if ($PSVersionTable.PSVersion.Major -lt 7) { throw 'Cần PowerShell 7.' }
if (-not $env:PGPASSWORD -or -not $env:WORKSPHERE_TEST_PASSWORD) { throw 'Cần PGPASSWORD và WORKSPHERE_TEST_PASSWORD.' }

function Query-Database([string]$Sql) {
    $response = & $Psql -X -w -h 127.0.0.1 -U postgres -d $Database -qAt -v ON_ERROR_STOP=1 -c $Sql
    if ($LASTEXITCODE -ne 0) { throw 'Truy vấn PostgreSQL thất bại.' }
    return $response
}

function Post-Json([string]$Url, [hashtable]$Body, [hashtable]$Headers = @{}) {
    Invoke-WebRequest -Uri $Url -Method Post -Headers $Headers -SkipHttpErrorCheck -TimeoutSec 115 -ContentType 'application/json; charset=utf-8' -Body ($Body | ConvertTo-Json -Depth 5 -Compress)
}

$started = Get-Date
$cases = Get-Content -LiteralPath (Join-Path $PSScriptRoot 'task-recommendation-cases.json') -Raw | ConvertFrom-Json
$email = Query-Database "SELECT email FROM users WHERE system_role='ADMIN' AND status='ACTIVE' ORDER BY id LIMIT 1"
$login = Post-Json "$ApiBase/auth/login" @{email=$email;password=$env:WORKSPHERE_TEST_PASSWORD}
if ($login.StatusCode -ne 200) { throw "Đăng nhập kiểm thử trả HTTP $($login.StatusCode)." }
$token = ($login.Content | ConvertFrom-Json).data.token
if (-not $token) { throw 'API đăng nhập không trả token.' }
$headers = @{Authorization="Bearer $token"}
$results = [Collections.Generic.List[object]]::new()
$version = Query-Database "SELECT extversion FROM pg_extension WHERE extname='vector'"

foreach ($case in $cases) {
    $timer = [Diagnostics.Stopwatch]::StartNew()
    $result = [ordered]@{
        id=$case.id; label=$case.label; projectId=$case.projectId; title=$case.title; description=$case.description
        workload=$case.workload; expected=$case.expected; status='FAIL'; http=$null; count=$null
        topSpecialty=$null; topScore=$null; claudeReasons=$null; confirmation=$null; details=$null; seconds=$null
    }
    try {
        $projectId = [int]$case.projectId
        $allowed = @(Query-Database "SELECT u.id FROM project_members m JOIN users u ON u.id=m.user_id WHERE m.project_id=$projectId AND u.status='ACTIVE' AND u.system_role NOT IN ('ADMIN','HR')")
        $reply = Post-Json "$ApiBase/ai/task-recommendations" @{projectId=$projectId;title=$case.title;description=$case.description;workload=$case.workload} $headers
        $result.http = [int]$reply.StatusCode
        if ($result.http -ne 200) { throw "API trả HTTP $($result.http)." }
        $data = ($reply.Content | ConvertFrom-Json).data
        $candidates = @($data.candidates | Where-Object { $null -ne $_ })
        $result.count = $candidates.Count
        $result.confirmation = [bool]$data.criteria.needsConfirmation
        $result.claudeReasons = @($candidates | Where-Object { $_.reasonSource -eq 'CLAUDE' -and -not [string]::IsNullOrWhiteSpace(($_.reasons -join ' ')) }).Count
        if ($candidates.Count -gt 0) {
            $id = [long]$candidates[0].userId
            $result.topSpecialty = Query-Database "SELECT COALESCE(NULLIF(department_business,''),'Chưa ghi nghiệp vụ') FROM employee_profiles WHERE user_id=$id"
            $result.topScore = $candidates[0].score
        }
        if ($candidates.Count -gt 5) { throw 'API trả quá năm ứng viên.' }
        for ($i = 0; $i -lt $candidates.Count; $i++) {
            $candidate = $candidates[$i]
            if ("$($candidate.userId)" -notin $allowed) { throw 'Có ứng viên nằm ngoài phạm vi dự án hoặc không đủ quyền nhận việc.' }
            if ($i -gt 0 -and $candidate.score -gt $candidates[$i-1].score) { throw 'Danh sách không theo thứ tự điểm giảm dần.' }
            if ($candidate.projectedLoadUnits -ne $candidate.currentLoadUnits + @{LOW=1;MEDIUM=2;HIGH=4}[$case.workload]) { throw 'Tải dự kiến sai trọng số task mới.' }
            if ($candidate.exceedsCapacity -ne ($candidate.projectedLoadUnits -gt $candidate.capacityUnits)) { throw 'Cờ vượt tải không khớp với tải dự kiến.' }
        }
        if ($case.topUserId) {
            if ($candidates.Count -eq 0 -or $id -ne $case.topUserId) { throw 'Ứng viên đứng đầu khác kỳ vọng.' }
            if ($case.id -eq 'TC08' -and $candidates.Count -ne 1) { throw 'Dự án nhỏ chỉ có một người đủ điều kiện.' }
            if ($result.claudeReasons -ne $candidates.Count) { throw 'Có lý do thiếu hoặc chưa được Claude viết.' }
        } elseif ($case.id -eq 'TC09' -and $candidates.Count -ne 0) {
            throw 'Vẫn có gợi ý dù không có hồ sơ thể hiện CEFR B2 trở lên.'
        } elseif ($case.id -eq 'TC10' -and (-not $result.confirmation -or $candidates.Count -ne 0)) {
            throw 'Hệ thống cần yêu cầu làm rõ và chưa nên trả ứng viên.'
        }
        $result.status = 'PASS'
        $result.details = 'Đạt kỳ vọng của ca và các kiểm tra chung.'
    } catch {
        $result.details = $_.Exception.Message
    } finally {
        $timer.Stop()
        $result.seconds = [math]::Round($timer.Elapsed.TotalSeconds, 2)
        $results.Add([pscustomobject]$result)
        Write-Host "$($case.id) [$($result.status)] $($case.label)"
    }
}

$failed = @($results | Where-Object status -EQ 'FAIL').Count
$path = [IO.Path]::GetFullPath($ResultPath)
New-Item -ItemType Directory -Path (Split-Path -Parent $path) -Force | Out-Null
[ordered]@{
    startedAt=$started.ToString('o');finishedAt=(Get-Date).ToString('o');pgvector=$version
    total=$results.Count;passed=$results.Count-$failed;failed=$failed;cases=$results
} | ConvertTo-Json -Depth 7 | Set-Content -LiteralPath $path -Encoding utf8
Write-Host "Kết quả: $($results.Count-$failed)/$($results.Count) đạt."
if ($failed -gt 0) { exit 1 }
