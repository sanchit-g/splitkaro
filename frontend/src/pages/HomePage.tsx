import { useApiStatus } from '@/features/health/useApiStatus'

export function HomePage() {
  const { isPending, isError } = useApiStatus()

  const status = isPending
    ? { label: 'Checking API…', className: 'bg-gray-100 text-gray-700' }
    : isError
      ? { label: 'API unreachable', className: 'bg-red-100 text-red-800' }
      : { label: 'API connected', className: 'bg-green-100 text-green-800' }

  return (
    <main className="mx-auto flex min-h-screen max-w-xl flex-col items-center justify-center gap-4 p-6 text-center">
      <h1 className="text-4xl font-semibold tracking-tight">Splitter</h1>
      <p className="text-gray-600">Split expenses with friends, without the awkward maths.</p>
      <span role="status" className={`rounded-full px-3 py-1 text-sm ${status.className}`}>
        {status.label}
      </span>
    </main>
  )
}
