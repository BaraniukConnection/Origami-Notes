<p align="center">
  <img src="docs/icon.png" width="96" height="96" alt="Origami Notes icon">
</p>

<h1 align="center">Origami Notes</h1>

<p align="center">
  A folder-first notes app for Android, part of the Oxygen Theme family.<br>
  Notes, tasks and lists in one tidy tree. No account, no cloud, no tracking: everything stays on your phone.
</p>

<p align="center">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="docs/banner-dark.png">
    <img src="docs/banner.png" alt="Origami Notes: home grid, task board, folder tree and the editor, in light and dark themes">
  </picture>
</p>

**Version:** B21 [Organise] · **Android:** 8.0+ (API 26) · **Status:** beta · **License:** MPL 2.0

---

## Why Origami Notes

- **Folders come first.** Ideas live in folders, and folders live in folders, as deep as you like: *Food › From Mom › Grandma's borscht*. Search is there to help, not to replace the structure.
- **One app for every kind of note.** A paragraph, a shopping list and a plan for the day each get an editor built for them, and they all sit side by side in the same folder.
- **Clean, not engineered.** Material 3, one green accent, generous spacing. Formatting tools live at the bottom of the editor and stay out of the way until you need them.
- **Yours, offline.** No sign-in and no network access. Notes are stored on the device, and a JSON export lets you take them anywhere.

## Features

### Folders
- Unlimited nesting. Folder chips across the top take you down a level; the arrow brings you back
- **Branches**: the whole tree on one screen, with folders and notes together, collapsible at every level
- **Assign mode**: drag notes and folders to reorder them, drop one onto another to nest it, or pull it back out
- Pinned notes stay at the top of the grid, and you arrange them yourself: give each one a size (*Square*, *Wide*, *Tall* or *Full*) and move it where it suits you. Everything else sorts by *Last Created*, *Last Changed* or *Last Open*
- Search across titles and text

### Three kinds of note
Hold the **+** button to choose what you're making.

| | |
|---|---|
| **Note** | Rich text: font size, **bold**, *italic*, underline, ~~strikethrough~~, eight text colours and highlight colours |
| **Task** | A board of tiles. Mark a task *Normal*, *Medium* or *Critical* and its tile grows to match, so the important things are the big things |
| **List** | A quick checklist with one level of sub-items. Drag a row by its handle to move it, sideways to nest it under the row above |

Ticked items move into a *completed* group at the bottom. In Settings you can send them to the top or leave them in place instead, separately for tasks and for lists.

### Links
- **Web links**: paste a URL and it becomes a link by itself, or attach one to any selected text
- **Note links**: link a word to another note and tap it to jump there, for mind-map style connections between ideas
- Optional confirmation before a link leaves the app

### Home screen widgets
- **Tasks List**: today's tasks, ticked off right on the home screen
- **One Note**: any note you pick, drawn the way it looks in the app, formatting included
- **One Folder**: the notes in a folder you choose

### Settings
- Theme: **Light** (default) or **Dark**
- Where completed tasks and list items go: bottom, top or in place
- How many items a list or task card previews on the home screen: one to four
- **Export** all notes and folders to a JSON file, and **import** them back

## Screenshots

| Home | Folder | Branches | Create |
|:-:|:-:|:-:|:-:|
| <img src="docs/screenshots/home-light.png" width="200"> | <img src="docs/screenshots/folder-light.png" width="200"> | <img src="docs/screenshots/tree-light.png" width="200"> | <img src="docs/screenshots/create-light.png" width="200"> |
| **Note** | **Text colour** | **Task board** | **List** |
| <img src="docs/screenshots/editor-light.png" width="200"> | <img src="docs/screenshots/format-light.png" width="200"> | <img src="docs/screenshots/tasks-light.png" width="200"> | <img src="docs/screenshots/list-light.png" width="200"> |

<details>
<summary><b>Dark theme</b></summary>

| Home | Folder | Branches | Create |
|:-:|:-:|:-:|:-:|
| <img src="docs/screenshots/home-dark.png" width="200"> | <img src="docs/screenshots/folder-dark.png" width="200"> | <img src="docs/screenshots/tree-dark.png" width="200"> | <img src="docs/screenshots/create-dark.png" width="200"> |
| **Note** | **Text colour** | **Task board** | **List** |
| <img src="docs/screenshots/editor-dark.png" width="200"> | <img src="docs/screenshots/format-dark.png" width="200"> | <img src="docs/screenshots/tasks-dark.png" width="200"> | <img src="docs/screenshots/list-dark.png" width="200"> |

</details>

<details>
<summary><b>Settings</b></summary>

| Light | Dark |
|:-:|:-:|
| <img src="docs/screenshots/settings-light.png" width="200"> | <img src="docs/screenshots/settings-dark.png" width="200"> |

</details>

## Roadmap

Origami Notes is in active development. Next on the list, in roughly this order:

- **Whiteboard**: a freeform canvas with shapes, marker, highlighter, eraser and links to other notes
- **Drawing**: a quick sketchpad with pen, highlighter, fill, eraser and up to five layers
- **Inserts inside any note**: image, video, voice recording, table, web link card, code block and quote block
- **Note backgrounds**: a custom colour or a preset pattern
- **Sync, if you want it**: optional backup to a cloud you choose (Google Drive, OneDrive, Dropbox, Nextcloud or your own server). It will always stay off by default

The app is and will stay free and open source, and so will its export format.

## Install

Download [`releases/OrigamiNotes-B21.apk`](releases/OrigamiNotes-B21.apk), open it on your phone and allow installing from this source when Android asks.

Coming from B18? B21 is signed with a new key, so it does not install over it: in B18 go to **Settings → Export notes**, uninstall, install B21 and **Import** the file. Later releases update in place.

## Build from source

You need JDK 17 or 21 (Gradle 8.13 does not run on newer ones) and the Android SDK (platform 34).

```bash
cd OrigamiNotesAndroid
./gradlew :app:assembleDebug
```

The APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

```bash
./gradlew :app:testDebugUnitTest
```

75 unit tests cover the note block model (rich text, tasks and the plain-text copy), list nesting, note types and URL detection; 10 more cover the text editor (`./gradlew :typer:testDebugUnitTest`).

## Under the hood

- **Kotlin**, **Jetpack Compose** and **Material 3**, themed with Vision DesignSystem colours and Manrope
- **Room** for folders and notes, **DataStore** for settings, **Glance** for the widgets
- **VDS: Typer**, the text editor: our own copy of Compose Rich Editor (module `typer/`), with fixes for keyboard autocorrect, highlights and links
- **The block model:** a note's body is a list of blocks (rich text or task) stored as JSON. Next to it the app keeps a plain-text copy, so search, card previews, widgets and export never have to parse the blocks.
- **One place to add a note type:** each kind of note (`NoteType`) declares what its body is made of and how its tasks are laid out. The creation menu, editor, card previews, tree icons and widgets all read from it.

```
OrigamiNotesAndroid/app/src/main/java/com/origaminotes/app/
├── data/        Room entities and DAOs, note blocks, note types, repository
├── ui/
│   ├── screens/     editor, settings, what's new
│   ├── components/  note grid, folder tree, task board and checklist, editor toolbar
│   └── theme/       Oxygen colours and typography
└── widget/      Glance widgets: tasks, one note, one folder

OrigamiNotesAndroid/typer/   VDS: Typer, the rich-text engine (see typer/NOTICE)
```

## License

Origami Notes is released under the [Mozilla Public License 2.0](LICENSE). You can use, modify and ship it, including inside larger projects; changes to Origami Notes' own files must stay open under the same license.

## Third-party

| | License |
|---|---|
| [Compose Rich Editor](https://github.com/MohamedRejeb/compose-rich-editor), the base of VDS: Typer | Apache License 2.0 |
| [Manrope](https://github.com/sharanda/manrope) font | SIL Open Font License 1.1 |
| [Material Icons](https://github.com/google/material-design-icons) | Apache License 2.0 |
| AndroidX: Compose, Room, DataStore, Glance, Navigation | Apache License 2.0 |
