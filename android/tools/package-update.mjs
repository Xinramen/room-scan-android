import { readFile, writeFile, mkdir, copyFile } from 'node:fs/promises';
import { createHash } from 'node:crypto';
import { resolve, join, relative } from 'node:path';
import { spawnSync } from 'node:child_process';

// Run after the Android build/tests. A publication is atomic only when the APK
// and update.json are committed together. No credentials or signing keys enter
// this staging directory.
const root = resolve(import.meta.dirname, '../..');
const android = join(root, 'android');
const output = join(root, 'outputs/android/github-upload');
const gradle = await readFile(join(android, 'app/build.gradle'), 'utf8');
const versionName = gradle.match(/versionName\s+'([^']+)'/)?.[1];
const versionCode = Number(gradle.match(/versionCode\s+(\d+)/)?.[1]);
if (!versionName || !Number.isInteger(versionCode) || versionCode < 2) throw Error('Invalid Android release version');
const apk = await readFile(join(android, 'app/build/outputs/apk/debug/app-debug.apk'));
const sha256 = createHash('sha256').update(apk).digest('hex');
const apkName = `room-scan-${versionName}-debug.apk`;
const notes = process.env.ROOM_SCAN_RELEASE_NOTES || 'Bug fixes and improvements. Your saved rooms are preserved.';
if (notes.length > 2000) throw Error('Release notes must be no longer than 2000 characters');
await mkdir(output, { recursive: true });
await writeFile(join(output, apkName), apk);
const manifest = {
  schemaVersion: 1, packageName: 'com.roomclear.scan', versionCode, versionName,
  apkUrl: `https://raw.githubusercontent.com/Xinramen/room-scan-android/main/${apkName}`,
  sha256, sizeBytes: apk.length,
  notes,
};
await writeFile(join(output, 'update.json'), JSON.stringify(manifest, null, 2) + '\n');
for (const file of ['BUILD-FLOW.md', 'VALIDATION.md', 'FOUR-PHOTO-GUIDE.md']) await copyFile(join(android, file), join(output, file));

// ZIP the authored project, omitting build outputs, local SDK configuration,
// signing keys and caches. Use Python's standard library for a portable archive.
const python = process.env.PYTHON || 'python';
const zipScript = `import pathlib,zipfile,sys
root=pathlib.Path(sys.argv[1]); archive=pathlib.Path(sys.argv[2])
with zipfile.ZipFile(archive,'w',zipfile.ZIP_DEFLATED) as z:
 for p in root.rglob('*'):
  rel=p.relative_to(root)
  if any(part in ('.gradle','build','__pycache__','.git') for part in rel.parts): continue
  if p.is_file() and p.name!='local.properties' and p.suffix not in ('.keystore','.jks','.pem'):
   z.write(p,pathlib.Path('android')/rel)
`;
const zipResult = spawnSync(python, ['-c', zipScript, android, join(output, 'room-scan-source.zip')], { encoding: 'utf8' });
if (zipResult.status !== 0) throw Error(zipResult.stderr || 'Could not package Android source');

const instructions = `# Room Scan Android

Build an estimated four-wall room from four guided, tracked camera photos and matching corner marks. No measurements or markers. Blender is optional on a computer. The old automatic surface scan remains experimental.

## Install once, then update inside the app

1. [Download version ${versionName}](./${apkName}?raw=true) on your Android phone and install it over the previous version. Do not uninstall: the signing key and app ID are unchanged, so Android can preserve saved rooms.
2. Open Room Scan. Future versions are checked automatically when you open the Home screen (at most once an hour after a successful check).
3. Tap **Update app** when offered, or **Check for updates** on Home. The app fetches the APK itself; there is no need to visit GitHub.
4. On the first in-app update, Android asks you to allow Room Scan to install updates. Each installation still needs Android's confirmation.

An update is still an APK download, handled inside Room Scan. It is not a silent install or a code change without a new build. A fix must be built, signed, and published with a higher versionCode.

## Project and documentation

- [Browse Android source](./android)
- [Complete Android source](./room-scan-source.zip)
- [Capture and update flow chart](./BUILD-FLOW.md)
- [Detailed four-photo capture instructions and reconstruction method](./FOUR-PHOTO-GUIDE.md)
- [Validation and remaining device checks](./VALIDATION.md)

Requires Android 8+ and an ARCore-compatible phone. On Home choose **Four-photo room** and follow its instructions. Photos 1/2 show the same opposite wall; photos 3/4 show the same starting wall. Mark floor-left, floor-right, ceiling-right and ceiling-left on each frozen image. The app triangulates the matching rays and fits a level floor, flat ceiling and four vertical walls, rejecting inconsistent captures. It does not depend on detected wall/floor planes. It still needs motion tracking and visible junctions. The result is an estimated shell with editable colours, not a textured scan or survey-grade CAD. Real-phone capture and installer acceptance still require device testing.

## Publish future fixes

Run \`./android/tools/publish-update.ps1 -Notes "Describe the fix"\` in PowerShell from the source workspace. It increments the version, builds and tests, stages the source and APK, commits and pushes to this repository, and verifies the public download. Git must be signed in through Git Credential Manager. The original signing keystore must be restored privately when using a new computer; never upload it. See [publishing instructions](./android/PUBLISHING.md).

Latest changes: ${notes}

Current APK SHA-256: \`${sha256}\`.
`;
await writeFile(join(output, 'README.md'), instructions);
console.log(JSON.stringify({ output: relative(root, output), apk: apkName, versionCode, sha256, sizeBytes: apk.length }, null, 2));
