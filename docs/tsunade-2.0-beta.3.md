# TsunaDE 2.0.0-beta.3 (148)

## Tsunami
- Preview candidates come from the selected wave filters, deduplicated and rotated without immediate repeats. A horizontal gesture on the idle portal previews another eligible track. Starting the wave uses the candidate visibly presented, not a random unrelated track. Ordinary playback is not changed by preview gestures.
- Artist portrait and album atmosphere are separate. Missing portraits use a drawn wave mark rather than an album pretending to be an artist. Background reflection has continuous alpha at the image edge and its lower boundary.
- Natural text metrics determine space for the title, artist, information and actions; queue controls precede the media library navigation. The layout adapts to landscape.
- The queue carousel no longer uses strong perspective rotations.

## Shared UI
- Cache inexpensive ambient gradient texture instead of reconstructing several full-screen gradient draws for every frame.
- Navigation scene timing begins at zero on the first frame and bounds the advance after a stalled frame. It can take longer on a heavily loaded device instead of jumping to the end of the animation.
- Recalculate list edge reveal only when layout, scroll, or reveal settling requires it.

## Verification
- Beta.2 passed the full Android smoke workflow. Beta.3 adds deterministic preview cycle and reflection boundary tests, checks stalled transition frames, and extends the Android portal scenario to verify preview swipe and matching playback seed.
- Real-device frame-time and energy use are not established by JVM tests or emulator screenshots alone.
