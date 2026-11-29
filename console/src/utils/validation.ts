export const passwordByteRule = {
  validator: (_rule: unknown, value?: string) => {
    if (value && (new TextEncoder().encode(value).length > 72 || value.includes('\0'))) {
      return Promise.reject(new Error('Parola en fazla 72 UTF-8 baytı olabilir ve boş karakter içeremez.'))
    }
    return Promise.resolve()
  },
}
