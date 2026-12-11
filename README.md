# IITrack

**Lost it? Track it. Found it? Return it.**

A Lost & Found board for MSU-IIT students, built for CCC 121. There are two versions in this folder:

- **Web version** (this folder's `.html` files). Data persists in the browser's `localStorage`.
- **JavaFX desktop version** in `javafx/` (see `javafx/README.md`). Data persists in a serialized file.

## Run the web version

Run a simple static server in this folder (for example `python -m http.server 8000`, then open http://localhost:8000), or use the VS Code Live Server extension. Google Fonts need internet access.

## Demo accounts (password `demo1234`)

- `mika@g.msuiit.edu.ph` posted the Hydro Flask and the Brown Wallet (both Found).
- `ari@g.msuiit.edu.ph` posted the lost items.

Claim lines only ever hold people who really claimed. To try one: sign in as Ari, claim Mika's **Brown Wallet** (the answer to its question is `Dela Cruz`), then sign in as Mika and open **My Reports → Verify & approve**. You can also create more accounts with Sign up (campus emails only). To see **Possible Matches Found!**, post a Lost "Brown wallet" (category Wallets, location CEBA) as Ari.

Older saved data is upgraded automatically: reports move onto the new category and location lists, and the earlier made-up claimants are removed.

## Features

- **Proof of ownership.** A Found report needs a private verification question and answer. The public board never shows them. Claiming opens a pop-up with the question, and the answer is stored with the claimant's place in line. The finder compares answers on the Verify page, strictly in line order, then approves (the item becomes **Claimed**, waiting for the handoff) or rejects. After the item is really handed over, the finder presses **Confirm handoff** and only then does it become **Returned**. If the handoff falls through, **Reopen claim** puts that person back at the front of the line.
- **Who can message whom.** On a Lost item anyone can message the owner. On a Found item you must join the claim line first (answering the private question), so the secret detail cannot be fished out through chat. The finder can message anyone in their claim line from the Verify page, and chats that already exist keep working.
- **Smart auto-matching.** Lost and Found reports are scored on category (2), location (2) and shared keywords (up to 3). A score of 4 or more shows a **Possible Matches Found!** badge on the report card, a matches list on the report page, and a notification.
- **Categories and locations.** Categories: IDs, Gadgets, Wallets, Keys, Tumblers, Umbrellas, Books, Bags, Others. Locations: CASS, CCS, CEBA, CED, CHS, CSM, COE, or Others, where the reporter types the place. Both lists live in `js/constants.js`.
- **Photos.** "Upload photo" shrinks the picture before saving. A post without a photo shows a drawn picture for its category. To give the sample posts real photos, drop files named like `itm-101.jpg` into `images/samples/` (see the README there).
- **Notifications.** The bell shows a gold unread counter and an activity list for: someone joining your claim line, a new chat message, and a possible match.
- **Save to a file.** On the Profile page, download a JSON backup of everything or restore from one.

## DSA map

| Requirement | File | Where you can see it |
|---|---|---|
| Linked List | `js/ds/linkedlist.js` | Report storage and CRUD; each chat's history is a linked list (the chat header shows its node count) |
| Queue (FIFO) | `js/ds/queue.js` | Claim line on each found item ("1st in line: @ari, 2nd in line: @mika"); the finder can only process the front |
| Stack (LIFO) | `js/ds/stack.js` | **Undo Last Action** (My Reports, item page, Verify page) and the **Recently viewed** sidebar on Home (newest on top); Search also has **Undo clear** for filters |
| Merge Sort / Quick Sort | `js/algo/sort.js` | Search page sort options. Alphabetical orders use Quick Sort, the others Merge Sort; the readout shows "Sorted N items in X ms using ..." |
| Binary Search | `js/algo/search.js` | Type a report ID such as `#IIT-0012` in Search (list is merge sorted first, then binary searched) |
| Linear Search | `js/algo/search.js` | Keyword search such as "wallet" |
| Bubble Sort | `js/algo/sort.js` | Kept for comparison; the screens do not use it |
| Runtime analysis | `js/app.js` | "Peek under the hood" activity panel |

Production replacement points are marked with `BACKEND HOOK` comments.
