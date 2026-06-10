$ProgressPreference = 'SilentlyContinue'
$outFile = 'D:\workspace\android-develop\compose-ui-lesson\gradle-8.7-all.zip'
if (Test-Path $outFile) { Remove-Item $outFile -Force }
Write-Host "Downloading gradle-8.7-all.zip from Aliyun mirror..."
Invoke-WebRequest -Uri 'https://mirrors.aliyun.com/gradle/distributions/v8.7.0/gradle-8.7-all.zip' -OutFile $outFile -UseBasicParsing
$size = (Get-Item $outFile).Length
Write-Host "Downloaded: $size bytes"
