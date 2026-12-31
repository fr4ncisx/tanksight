$ErrorActionPreference = 'Stop'

$certDir = Join-Path $PSScriptRoot '..\certs'
New-Item -ItemType Directory -Force -Path $certDir | Out-Null
$certDir = (Resolve-Path $certDir).Path

$tlsKey = Join-Path $certDir 'tanksight.key'
$tlsCert = Join-Path $certDir 'tanksight.crt'
$jwtPriv = Join-Path $certDir 'jwt-private.pem'
$jwtPub = Join-Path $certDir 'jwt-public.pem'
$extCfg = Join-Path $certDir 'san.cnf'

@"
[req]
distinguished_name = dn
x509_extensions = v3_req
prompt = no

[dn]
CN = tanksight.localhost

[v3_req]
subjectAltName = @alt_names
basicConstraints = CA:FALSE
keyUsage = digitalSignature, keyEncipherment
extendedKeyUsage = serverAuth

[alt_names]
DNS.1 = tanksight.localhost
DNS.2 = localhost
IP.1 = 127.0.0.1
"@ | Set-Content -Path $extCfg -NoNewline

if (-not (Test-Path $tlsKey) -or -not (Test-Path $tlsCert)) {
  & openssl req -x509 -nodes -newkey rsa:2048 -days 365 -keyout $tlsKey -out $tlsCert -config $extCfg
}
Remove-Item -Force -ErrorAction SilentlyContinue $extCfg

if (-not (Test-Path $jwtPriv) -or -not (Test-Path $jwtPub)) {
  & openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:2048 -out $jwtPriv
  & openssl pkey -in $jwtPriv -pubout -out $jwtPub
}

Write-Output "Certificates and dev JWT RSA keypair ready in $certDir"
