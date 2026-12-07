import type { ReactNode } from 'react'
import { ErrorState, LoadingState } from '../../components/States'
import { describeError } from '../../data/apiError'
import { SignInPage } from './SignInPage'
import { useSession } from './useSession'

/** Shows the application to a signed-in user and the sign-in page to anyone else. */
export function AuthGate({ children }: { children: ReactNode }) {
  const session = useSession()

  if (session.isPending) return <LoadingState />
  if (session.isError) return <ErrorState problem={describeError(session.error)} onRetry={() => session.refetch()} />
  if (session.data === null) return <SignInPage />
  return children
}
