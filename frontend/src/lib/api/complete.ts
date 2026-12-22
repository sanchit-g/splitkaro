/**
 * The generated types mark every field optional, because the spec does not say which are
 * always sent. The backend's responses are Java records, so all of them are.
 */
export type Complete<T> = T extends (infer Item)[]
  ? Complete<Item>[]
  : T extends object
    ? { [Key in keyof T]-?: Complete<NonNullable<T[Key]>> }
    : T
