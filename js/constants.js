/** Categories and campus locations shared by the report form, search filters, and sample data. */
export const CATEGORIES = ['IDs', 'Gadgets', 'Wallets', 'Keys', 'Tumblers', 'Umbrellas', 'Books', 'Bags', 'Others'];
export const LOCATIONS = ['CASS', 'CCS', 'CEBA', 'CED', 'CHS', 'CSM', 'COE', 'Others'];

/** Where an item is, in words: "CCS", or "Others: Gymnasium" for a place the reporter typed in. */
export const placeOf = (item) => (item.location === 'Others' ? (item.locationDetail ? `Others: ${item.locationDetail}` : 'Others') : item.location);
