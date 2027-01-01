# TsunaDE 2.0.0-beta.2 — motion and Tsunami

This build replaces the default transition composition and Tsunami portrait scene.
The previous beta's Android smoke test reported that a fast swipe did not collapse
the artist header. The new implementation gives the whole library viewport one
vertical gesture owner, including the hero, tabs, gaps and rows; an OverScroller
continues the same movement after release. Horizontal gestures and the alphabet
rail are excluded from that gesture owner. The compact library header is measured
at its natural size and shifts the rows and floating actions via compositor
properties instead of resizing the list repeatedly. Scroll position is retained.

Navigation keeps both complete screens on stationary backgrounds. The content
moves gently while the incoming opaque scene dissolves over the outgoing one;
transparent library surfaces have their own paired alpha blend. No detached cover
morph or full-screen hardware-layer upload at touch start. Gesture settlement
has been retuned and the motion clock accounts for delayed first frames.

The default Tsunami scene has a large adaptive portrait capsule, an explicit
start-wave action, and a distinct active control. The album artwork fills the
background with a vertically mirrored continuation and a colored fade above both.
The capsule uses the artist picture (a neutral placeholder if unavailable), not
a copy of the album cover. The default scene avoids the older full-screen
shader/blur path and stops continuous background animation when idle; optional
legacy effects remain in the code under the internal tsunamiLegacyGraphics switch.
Playback and queue handling are unchanged by this graphics update.

Validation: existing motion path tests, new adaptive portal geometry tests,
and Android smoke tests including slow partial/fast collapse, reopening,
navigation cancellation, and verification of the new portrait renderer.
Geometry tests are not a substitute for real device frame-timing and visual tests.
