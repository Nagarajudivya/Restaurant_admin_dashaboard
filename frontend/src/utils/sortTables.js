const { compare } = new Intl.Collator('en', { numeric: true })

/** Puts T2 before T10, which plain text sorting does not. Works on anything with a tableNumber. */
export const sortByTable = (rows) => [...rows].sort((a, b) => compare(a.tableNumber, b.tableNumber))
