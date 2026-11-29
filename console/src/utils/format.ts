export const money = (amountMinor: number, currency: string) => {
    return new Intl.NumberFormat('tr-TR', {style: 'currency', currency}).format(amountMinor / 100)
}

export const dateTime = (value: string) => {
    return new Intl.DateTimeFormat('tr-TR', {dateStyle: 'medium', timeStyle: 'short'}).format(new Date(value))
}

export const errorMessage = (error: unknown) => {
    return error instanceof Error ? error.message : 'İşlem tamamlanamadı. Lütfen tekrar dene.'
}

export const navigate = (path: string) => {
    window.location.hash = path
}
