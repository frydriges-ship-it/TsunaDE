# TsunaDE 2.0 migration beta 1 (146)

The main branch remains at 1.8.0. This branch is an incremental migration, not
a rewrite of the playback service or a finished migration of every screen.

- Shared Compose chrome: dock navigation, settings lists, generic action
  sheets and the compact quick menu use common action rows, typography and
  interruptible press feedback. Legacy XML/View content remains hosted
  natively, including the player, lyrics editor, equalizer and RecyclerView
  media lists; their existing controls and preferences are retained.
- Motion: the shared frame-clock release path is critically damped and
  preserves subpixel drag distance. The lower scene is stationary during
  transitions, so its edges cannot uncover the underlying canvas. Header
  touch ownership is separated from RecyclerView nested scrolling; scrolling
  rows no longer go through the activity's competing raw drag handler.
- Graphical reveal: geometry of artwork and the row background remains fixed,
  text has an independent continuous reveal within the padded row. Floating
  library controls reserve bottom scroll inset, avoiding overlap of the
  last row. Hero image gradients and global background use one field.
- Artwork: folder/album toolbar has direct cover selection, artist photo
  toolbar opens directly. A manually selected portrait takes precedence
  over an alternate-name link; linked cached verified portraits can still
  be used as fallback. Failed wave portrait requests can retry.
- Color and material: neutral artwork is bounded against unwanted chroma,
  background brightness is bounded by the chosen theme, and contrast
  picks actual black or white. Glass material takes its color from the skin
  instead of a fixed slate gray. System bars follow each route independently.
- Tsunami: stable cover geometry does not follow animated portal radius;
  cached cover rendering is keyed to the actual color. Avoid the unnecessary
  full cover saveLayer at full opacity.
- Existing app ID, signing mechanism, user data and audio engine are unchanged.
- New release-path unit tests and the existing Android smoke job run for
  the beta branch. Device frame timing and external provider availability
  still require physical testing.
