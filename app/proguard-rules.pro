# R8 rules for the release build. The libraries (Compose, ML Kit, OkHttp, coroutines) ship their own.
# Keep line numbers so a crash report still points at the right place.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
