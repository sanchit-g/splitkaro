import { useQuery } from '@tanstack/react-query'
import { api } from '@/lib/api/client'

export function useApiStatus() {
  return useQuery({
    queryKey: ['api-status'],
    queryFn: async () => {
      const { data, error } = await api.GET('/api/public/ping')
      if (error || !data) throw new Error('API unreachable')
      return data
    },
  })
}
