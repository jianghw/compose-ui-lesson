@echo off
set "JAVA_HOME=D:\Program Files\Android\Android Studio\jbr"
"C:\Users\hongwei\.gradle\wrapper\dists\gradle-8.7-bin\manual\gradle-8.7\bin\gradle.bat" --no-daemon -p "D:\workspace\android-develop\compose-ui-lesson" :shared:compileDebugKotlinAndroid --info 2>&1
