# Project-specific R8 rules. R8 is on in the release since M7 (isMinifyEnabled, isShrinkResources).
# No rule was needed: Room 3 (generated code, no reflection), kotlinx.serialization (plugin-generated serializers,
# library consumer rules) and Navigation 3 keys passed the whole Maestro suite 01-10 on the minified release APK.
# Add a rule here only for a class that R8 removed and the app reads by reflection, with the reason.
