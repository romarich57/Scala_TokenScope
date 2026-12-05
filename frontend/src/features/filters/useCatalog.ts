import { useQuery } from '@tanstack/react-query'
import { listModels, listProjects, listProviders } from '../../data/catalog'

export const catalogKeys = {
  all: ['catalog'] as const,
  projects: ['catalog', 'projects'] as const,
  providers: ['catalog', 'providers'] as const,
  models: ['catalog', 'models'] as const,
}

/** Projects, providers and models used by filters and forms. */
export function useCatalog() {
  const projects = useQuery({ queryKey: catalogKeys.projects, queryFn: listProjects })
  const providers = useQuery({ queryKey: catalogKeys.providers, queryFn: () => listProviders() })
  const models = useQuery({ queryKey: catalogKeys.models, queryFn: () => listModels() })

  return {
    projects: projects.data ?? [],
    providers: providers.data ?? [],
    models: models.data ?? [],
    isLoading: projects.isLoading || providers.isLoading || models.isLoading,
    error: projects.error ?? providers.error ?? models.error,
  }
}
