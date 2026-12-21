# R8 shrinks, optimises and obfuscates the launcher. Obfuscation, class repackaging and dropping debug
# line tables keep the release APK compact; mapping.txt (not shipped) maps a frame back.
-repackageclasses 'o'
