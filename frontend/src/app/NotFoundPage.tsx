import { Link } from 'react-router'
import { EmptyState } from '../components/States'

export function NotFoundPage() {
  return (
    <EmptyState
      title="Page not found"
      description="This address does not match any TokenScope screen."
      actions={
        <Link to="/" className="text-sm font-medium text-indigo-600 hover:underline dark:text-indigo-400">
          Back to the dashboard
        </Link>
      }
    />
  )
}
