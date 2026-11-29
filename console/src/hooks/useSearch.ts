import { useEffect, useState } from 'react'
import { errorMessage } from '../utils/format'

export const useSearch = <TRequest, TAnswer>(request: TRequest, search: (request: TRequest, signal?: AbortSignal) => Promise<TAnswer>) => {
  const [answer, setAnswer] = useState<TAnswer>()
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [revision, setRevision] = useState(0)

  useEffect(() => {
    const controller = new AbortController()
    setLoading(true)
    setError('')
    setAnswer(undefined)
    search(request, controller.signal)
      .then(result => { if (!controller.signal.aborted) setAnswer(result) })
      .catch(reason => { if (!controller.signal.aborted) setError(errorMessage(reason)) })
      .finally(() => { if (!controller.signal.aborted) setLoading(false) })
    return () => controller.abort()
  }, [request, search, revision])

  return { answer, loading, error, refresh: () => setRevision(value => value + 1) }
}
