# app/proguard-rules.pro

# Readable stack traces from the mapping file
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Enums are read back by name from SharedPreferences and files
-keepclassmembers enum * {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# Classes referenced only from the manifest are kept by AGP automatically
# (activities, ReportFileProvider). ViewModel constructors are kept by the lifecycle library rules.
