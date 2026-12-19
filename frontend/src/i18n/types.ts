/**
 * Types of the UI dictionaries. A value is either a string with {placeholders} or plural forms
 * chosen by Intl.PluralRules of the language.
 */
export type Plural = Partial<Record<Intl.LDMLPluralRule, string>> & { other: string }
export type Message = string | Plural

export const LANGUAGES = ['ru', 'en', 'ky'] as const
export type Language = (typeof LANGUAGES)[number]

/**
 * One area of the dictionary in all languages. The key set K is inferred from all three objects,
 * so a key missing in (or added only to) one language is a TypeScript error.
 */
export function defineMessages<K extends string>(messages: Record<Language, Record<K, Message>>) {
  return messages
}
