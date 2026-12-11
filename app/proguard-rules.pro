# Room, WorkManager and Compose ship their own consumer rules.
# Keep WorkManager workers (instantiated by reflection through their class name).
-keep class ma.juris.work.** { *; }
