#!/usr/bin/env python3
"""Patch the b62 AndroidManifest.xml for the bootstrap launcher."""
import re
import sys

ACTIVITY = '''
        <activity android:name="com.ea.games.r3_row.BootstrapActivity" android:configChanges="keyboard|keyboardHidden|orientation|screenSize|smallestScreenSize|uiMode" android:exported="true" android:label="@string/app_name" android:launchMode="singleTask" android:screenOrientation="sensorLandscape" android:theme="@android:style/Theme.Material.Light.NoActionBar">
            <intent-filter>
                <action android:name="android.intent.action.MAIN"/>
                <category android:name="android.intent.category.LAUNCHER"/>
            </intent-filter>
        </activity>'''


def main():
    path = sys.argv[1]
    with open(path) as f:
        manifest = f.read()

    if "com.ea.games.r3_row.BootstrapActivity" not in manifest:
        match = re.search(r"<application [^>]*>", manifest)
        if not match:
            raise SystemExit("application tag not found")
        manifest = manifest[:match.end()] + ACTIVITY + manifest[match.end():]

    pattern = re.compile(
        r'(<activity[^>]*android:name="com\.firemint\.realracing\.UnpackAssetsActivity"[^>]*>)'
        r'\s*<intent-filter>\s*'
        r'<action android:name="android\.intent\.action\.MAIN"/>\s*'
        r'<category android:name="android\.intent\.category\.LAUNCHER"/>\s*'
        r'</intent-filter>',
        re.S,
    )
    manifest, count = pattern.subn(r"\1", manifest, count=1)
    if count == 0:
        print("warning: UnpackAssetsActivity launcher filter not found; it may already be removed")

    with open(path, "w") as f:
        f.write(manifest)
    print("manifest patched: BootstrapActivity launcher")


if __name__ == "__main__":
    main()
