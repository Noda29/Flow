import { defineConfig } from 'orval'

// `npm run gen:api` reads the live OpenAPI of the backend and writes typed
// TanStack Query hooks + DTO types into src/api/generated (committed to git).
export default defineConfig({
  flow: {
    input: {
      target: 'http://localhost:8080/v3/api-docs',
    },
    output: {
      mode: 'tags-split',
      target: 'src/api/generated/endpoints.ts',
      schemas: 'src/api/generated/model',
      client: 'react-query',
      httpClient: 'axios',
      // Paths in the spec already start with /api, so no prefix here:
      // a non-empty baseUrl would produce /api/api/... requests.
      baseUrl: '',
      clean: true,
      override: {
        mutator: {
          path: 'src/api/http.ts',
          name: 'http',
        },
        query: {
          signal: true,
        },
      },
    },
  },
})
