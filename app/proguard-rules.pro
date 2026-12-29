# 保留行号与源文件属性，便于崩溃堆栈定位
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Kotlin 协程 / Compose / AndroidX 由各自 AAR consumer rules 自动提供，这里无需过度 keep。
