# IITrack JavaFX

Standalone desktop conversion of the IITrack campus lost-and-found app.

## Requirements

- JDK 21
- Apache Maven 3.9+

## Run

```bash
cd javafx
mvn clean javafx:run
```

Demo login:

- Email: `mika@g.msuiit.edu.ph`
- Password: `demo1234`

Application data is saved automatically (Java serialization) to `~/.iitrack/iitrack.dat`. Use **Back up data file** on the Profile screen to copy it somewhere safe. Data from earlier versions of the app is not readable and the app starts fresh with the new sample data.

Uploaded photos are copied and shrunk (max 900 px) into `assets/uploads/`, relative to the folder you run the app from (the `javafx` folder when you use `run.bat`, `run.sh` or `mvn clean javafx:run`). Reports without a photo show a custom vector illustration. To give the sample posts photos, put files named like `itm-101.jpg` in `assets/samples/` (see the README there).

The other demo login is `ari@g.msuiit.edu.ph` (same password). Claim lines only hold people who really claimed: claim Mika's Brown Wallet as Ari (answer `Dela Cruz`), then sign in as Mika and use **Verify** on My Reports. Older saves are upgraded automatically.

## Included

- Account creation and campus-email validation, sign in and sign out
- **Proof of ownership:** a private verification question and answer on Found reports, asked in a pop-up when someone claims; the finder verifies and approves on the **Verify** screen (the item becomes Claimed), then confirms the handoff to mark it Returned, or reopens the claim
- **Who can message whom:** anyone can message the owner of a Lost item; for a Found item you must join the claim line first, and the finder can message each claimant from the Verify screen
- **Smart auto-matching** between Lost and Found reports, with a **Possible Matches Found!** badge
- Categories (IDs, Gadgets, Wallets, Keys, Tumblers, Umbrellas, Books, Bags, Others) and locations (CASS, CCS, CEBA, CED, CHS, CSM, COE, or Others with a typed place) in the report form and the search filters
- **Photo upload** (file chooser) with resizing, plus illustrations as the default
- **Notifications:** bell with a gold counter, for claim-line joins, chat messages and matches
- Search, filtering and sorting, item details, claims, return status and deletion
- Personal reports, profile editing, item conversations, persistent data

## Data structures and algorithms (CCC 121)

| Requirement | Class | Where you can see it |
|---|---|---|
| Linked List | `LinkedItemList`, `LinkedMessageList` | Report storage; each chat history (the chat header shows the node count) |
| Queue (FIFO) | `SimpleQueue` | Claim line on the item screen ("1st in line: @ari"); the finder can only process the front |
| Stack (LIFO) | `SimpleStack` | **Undo last action** (My Reports, item and Verify screens), **Recently viewed** on Home, **Undo clear** on Search |
| Merge Sort / Quick Sort | `ItemAlgorithms` | Search sort options (alphabetical uses Quick Sort, the others Merge Sort), with "Sorted N items in X ms" |
| Binary Search | `ItemAlgorithms.binarySearchByRef` | Type `#IIT-0012` in Search |
| Linear Search | `ItemAlgorithms.linearSearch` | Keyword search |
| Bubble Sort | `ItemAlgorithms.bubbleSort` | Kept for comparison; the screens do not use it |

The board's rules (matching, claims, undo, notifications, chat) live in `service/BoardService.java` and `service/Matcher.java`, which do not depend on JavaFX.

This folder is independent of the web version in the project root.
