import '@testing-library/jest-dom/vitest'
import { cleanup, configure } from '@testing-library/react'
import { afterEach } from 'vitest'

afterEach(cleanup)

// Pages are downloaded on demand, and the first one takes longer on a busy computer.
configure({ asyncUtilTimeout: 5000 })
