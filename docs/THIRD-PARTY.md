# Third-party components

| Component | Version / provenance |
| --- | --- |
| Android Gradle Plugin / wrapper | 8.10.1 / Gradle 8.11.1. [Wrapper licence](../gradle/WRAPPER-LICENSE.txt). Wrapper ZIP checksum pinned. |
| AndroidX Media3 | 1.5.1. ExoPlayer, HLS, UI and OkHttp data source. [Project](https://github.com/androidx/media). |
| LibVLC | libvlc-all 3.7.8. [Android bindings](https://code.videolan.org/videolan/libvlcjni). The published POM identifies LGPL 2.1. Native modules and bundled codecs require separate review. |
| OkHttp and Digest | [OkHttp](https://github.com/square/okhttp) 4.12.0 and io.github.rburgst:okhttp-digest 3.1.1. |
| Other runtime archives | [Resolved inventory](../app/src/main/assets/third-party-notices.txt), refreshed by the build. |

The PolyForm-Noncommercial-1.0.0 designation covers the original project code. Gradle fetches external components. The collected notices are a technical inventory, not a complete licence assessment. Before distributing any binary, verify the exact native libraries, applicable terms, attribution, source and relinking obligations. Do not assume the Java wrapper's metadata covers every module.

Previews use generated background and camera stills, demonstration programme data, a locally rendered setup form and illustrative channel identifiers. They contain no subscriber stream or production QR ticket. Names and marks belong to their owners. No endorsement is implied. See also [VideoLAN's legal information](https://www.videolan.org/legal.html).

## Native libraries · distribution pending

[56 runtime components and POMs](DEPENDENCIES.md) · [SHA-256 reference](runtime-sha256.tsv) · [licence texts](../app/src/main/assets/licenses).

The [libvlc-all 3.7.8 POM](https://repo.maven.apache.org/maven2/org/videolan/android/libvlc-all/3.7.8/libvlc-all-3.7.8.pom) declares LGPL 2.1. In both packaged ARM versions, `libvlc.so` contains `3.0.25 Vetinari`, `x264 - core` and `x264_encoder`. [VideoLAN's x264 page](https://www.videolan.org/developers/x264.html) describes GPL and commercial licensing options. Strings alone do not establish which terms apply or who holds additional permissions.

Before distributing any APK, AAB or other combined binary, obtain the exact source and build configuration matching these files, inventory compiled modules and their terms and check compatibility with your chosen distribution terms. Preserve required notices, arrange corresponding source access and verify modification, replacement, relinking and debugging rights as applicable. If unresolved, replace or rebuild the affected library with documented compatible modules. Read [VideoLAN legal information](https://www.videolan.org/legal.html) and [LGPL 2.1, especially section 6](https://www.gnu.org/licenses/old-licenses/lgpl-2.1.html). Merely adding a copy of the GPL does not resolve a conflict.

For the original application code, keep [LICENSE](../LICENSE) and [NOTICE](../NOTICE) with redistributed copies. Original contributions, third-party code and artwork require distinct rights checks. No rights to broadcaster marks or third-party content are granted.

## Additional bundled files

The [per-file inventory](libvlc-assets.tsv) covers 33 Lua scripts and one HRTF data file found byte-for-byte in the VideoLAN archive, APK and AAB. Of these scripts, 31 carry GPL-2.0-or-later headers. Two others have public domain and MIT-style notices. The audio data file identifies LGPL-2.1-or-later. These findings concern their respective files. They do not determine the licence of the combined app. Preserve the relevant licence and copyright notices and review the redistribution and source requirements separately. Package contents alone cannot establish whether a given lookup script is active during playback.
