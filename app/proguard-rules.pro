# Keep AccessibilityService entry point explicit for system binding in release builds.
-keep public class io.github.kimi224.musicshield.service.ShieldAccessibilityService {
    public <init>();
}
