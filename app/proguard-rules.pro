# Add project specific ProGuard rules here.
# You can control the set of applied configuration files using the
# proguardFiles setting in build.gradle.
#
# For more details, see
#   http://developer.android.com/guide/developing/tools/proguard.html

# Preserve source file and line numbers so release stack traces can be
# de-obfuscated using app/build/outputs/mapping/release/mapping.txt.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Keep enum constant names persisted in SQLite (tagstash_audit_logs.db)
# and restored via Enum.valueOf(...) in AuditLogDatabaseHelper.
-keepclassmembers enum com.anshuman.tagstash.data.model.AuditActionType {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}
-keepclassmembers enum com.anshuman.tagstash.data.model.AuditItemOutcome {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}
