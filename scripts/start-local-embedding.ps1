$ErrorActionPreference = 'Stop'
$backendRoot = Split-Path -Parent $PSScriptRoot
$runtime = Join-Path $backendRoot '.tools/local-embedding'
$server = Join-Path $runtime 'llama/llama-server.exe'
$model = Join-Path $runtime 'Qwen3-Embedding-0.6B-Q8_0.gguf'
if (-not (Test-Path -LiteralPath $server) -or -not (Test-Path -LiteralPath $model)) {
    throw 'Thiếu llama-server hoặc model Qwen trong .tools/local-embedding.'
}

$serverArgs = @(
    '--model', ('"' + $model + '"'), '--alias', 'qwen3-embedding-0.6b',
    '--embeddings', '--pooling', 'last', '--ctx-size', '4096',
    '--batch-size', '4096', '--ubatch-size', '2048', '--parallel', '1', '--threads', '4',
    '--host', '127.0.0.1', '--port', '11435'
)
$process = Start-Process -FilePath $server -ArgumentList $serverArgs `
    -WorkingDirectory (Split-Path -Parent $server) -WindowStyle Hidden -PassThru `
    -RedirectStandardOutput (Join-Path $runtime 'server.out.log') `
    -RedirectStandardError (Join-Path $runtime 'server.err.log')
Write-Output "Embedding server PID: $($process.Id)"
