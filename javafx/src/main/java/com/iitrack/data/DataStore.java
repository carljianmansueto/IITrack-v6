package com.iitrack.data;

import com.iitrack.model.AppData;
import com.iitrack.model.Catalog;
import com.iitrack.model.Conversation;
import com.iitrack.model.Item;
import com.iitrack.model.Notification;
import com.iitrack.model.User;
import com.iitrack.service.AuthService;

import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public class DataStore {
    private final Path file = Path.of(System.getProperty("user.home"), ".iitrack", "iitrack.dat");

    public Path file() { return file; }
    private AppData data;

    public DataStore() {
        data = load();
    }

    public AppData data() { return data; }

    public void save() {
        try {
            Files.createDirectories(file.getParent());
            try (ObjectOutputStream output = new ObjectOutputStream(Files.newOutputStream(file))) {
                output.writeObject(data);
            }
        } catch (IOException exception) {
            throw new IllegalStateException("Could not save IITrack data.", exception);
        }
    }

    public void reset() {
        data = defaults();
        save();
    }

    private AppData load() {
        if (Files.exists(file)) {
            try (ObjectInputStream input = new ObjectInputStream(Files.newInputStream(file))) {
                return migrate((AppData) input.readObject());
            } catch (IOException | ClassNotFoundException | ClassCastException ignored) {
                // A fresh data set is safer than leaving the application unusable.
            }
        }
        AppData defaults = defaults();
        data = defaults;
        save();
        return defaults;
    }

    /** Moves an older save onto the current lists and (once) removes the made-up sample claimants. */
    static AppData migrate(AppData data) {
        for (Item item : data.getItems()) {
            if (!Catalog.CATEGORIES.contains(item.getCategory())) {
                String name = item.getName().toLowerCase();
                item.setCategory(switch (item.getCategory()) {
                    case "Wallets & Keys" -> name.contains("key") ? "Keys" : "Wallets";
                    case "Tumblers & Umbrellas" -> name.contains("umbrella") ? "Umbrellas" : "Tumblers";
                    case "Bags, Apparel & Others" -> name.matches(".*(bag|backpack|tote).*") ? "Bags" : "Others";
                    case "ID" -> "IDs";
                    case "Gadget" -> "Gadgets";
                    case "Wallet" -> "Wallets";
                    case "Tumbler" -> "Tumblers";
                    case "Bag" -> "Bags";
                    default -> "Others";
                });
            }
            if (!Catalog.LOCATIONS.contains(item.getLocation())) {
                if (item.getLocationDetail().isBlank()) item.setLocationDetail(item.getLocation());
                item.setLocation("Others");
            }
        }
        if (data.getDataVersion() < 3) {
            java.util.Set<String> fake = java.util.Set.of("user-cheann", "user-carl");
            data.getUsers().removeIf(user -> fake.contains(user.getId()));
            data.getNotifications().removeIf(note -> fake.contains(note.getUserId())
                    || note.getText().contains("@cheann") || note.getText().contains("@carl"));
            for (Item item : data.getItems()) {
                item.getClaims().removeIf(claim -> fake.contains(claim.userId())
                        || (item.getId().equals("itm-109") && claim.userId().equals("user-sample") && claim.answer().equals("Santos")));
            }
            data.setDataVersion(3);
        }
        return data;
    }

    private AppData defaults() {
        AppData result = new AppData();
        User mika = AuthService.createUser("user-demo", "Mika Santos", "mika@g.msuiit.edu.ph", "demo1234", LocalDate.now().minusDays(45));
        User ari = AuthService.createUser("user-sample", "Ari Villanueva", "ari@g.msuiit.edu.ph", "demo1234", LocalDate.now().minusDays(80));
        result.getUsers().addAll(List.of(mika, ari));

        // id, name, type, category, location, typed place (for "Others"), description, verification question, answer (found items only)
        String[][] samples = {
                {"itm-101", "Black Hydro Flask", "found", "Tumblers", "Others", "Library", "Found beside the second-floor reading nook. Has two tiny stickers.", "Which sticker is near the bottom of the flask?", "sun"},
                {"itm-102", "Blue IIT ID Lace", "lost", "IDs", "CCS", "", "My ID lace has a small pixel-art keychain."},
                {"itm-103", "Scientific Calculator", "found", "Gadgets", "COE", "", "Casio calculator left in Room 203 after class.", "What surname is written on the back?", "Reyes"},
                {"itm-104", "Maroon Umbrella", "lost", "Umbrellas", "Others", "Main Gate", "Foldable umbrella with a wooden handle."},
                {"itm-105", "Canvas Tote Bag", "found", "Bags", "CASS", "", "Cream tote with notebooks inside.", "What patch is on the strap?", "Nike"},
                {"itm-106", "Silver House Keys", "lost", "Keys", "Others", "Gymnasium", "Three keys with a red carabiner."},
                {"itm-107", "Wireless Earbuds", "found", "Gadgets", "CED", "", "White earbuds in a transparent case.", "What color is the case lining?", "pink"},
                {"itm-108", "Data Structures Book", "lost", "Books", "CCS", "", "Borrowed copy with yellow highlights."},
                {"itm-109", "Brown Wallet", "found", "Wallets", "CEBA", "", "No cash; school receipt is inside.", "What is the name on the receipt?", "Dela Cruz"},
                {"itm-110", "Denim Jacket", "lost", "Others", "CHS", "", "Oversized jacket with a CCC patch."},
                {"itm-111", "Purple Backpack", "found", "Bags", "CSM", "", "Small backpack turned over to the desk.", "What keychain hangs on the zipper?", "star"},
                {"itm-112", "Drafting Ruler", "lost", "Others", "COE", "", "Transparent 30cm ruler with initials."}
        };
        for (int index = 0; index < samples.length; index++) {
            String[] sample = samples[index];
            boolean mine = index % 4 == 0;
            boolean found = sample[2].equals("found");
            Item item = new Item(sample[0], String.format("IIT-%04d", index + 1), sample[1], sample[2], sample[3],
                    sample[4], sample[6], LocalDateTime.now().minusDays(index % 8), index == 4 ? "Returned" : "Open",
                    mine ? mika.getId() : ari.getId(), mine ? mika.getName() : ari.getName(), "assets/samples/" + sample[0] + ".jpg",
                    found ? "With finder / campus security" : "",
                    8.2284 + (index % 4) * .0005, 124.2452 + (index % 3) * .0006,
                    found ? sample[7] : "", found ? sample[8] : "");
            item.setLocationDetail(sample[5]);
            result.getItems().add(item);
        }
        result.setNextRef(samples.length + 1);

        Conversation conversation = new Conversation("c1", "itm-101", List.of(mika.getId(), ari.getId()));
        conversation.getMessages().add(new Conversation.Message("msg-1", ari.getId(),
                "Hi! Does the flask have a sun sticker?", LocalDateTime.now().minusDays(1)));
        conversation.getMessages().add(new Conversation.Message("msg-2", mika.getId(),
                "It does! Tell me one more detail so I can verify.", LocalDateTime.now().minusDays(1)));
        result.getConversations().add(conversation);
        result.getNotifications().add(new Notification("n2", mika.getId(), "New message from @ari",
                Notification.View.CHAT, "c1", LocalDateTime.now().minusHours(20)));
        result.setDataVersion(3);
        return result;
    }
}
