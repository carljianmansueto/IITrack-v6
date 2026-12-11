package com.iitrack.model;

import java.util.List;

/** Categories and campus locations shared by the report form and the search filters. */
public final class Catalog {
    public static final List<String> CATEGORIES = List.of(
            "IDs", "Gadgets", "Wallets", "Keys", "Tumblers", "Umbrellas", "Books", "Bags", "Others");
    public static final List<String> LOCATIONS = List.of("CASS", "CCS", "CEBA", "CED", "CHS", "CSM", "COE", "Others");

    private Catalog() {}
}
