export class PagingContext {
  page = 0
  size = 12
}

export type ExecutionStatus = 'SUCCESS' | 'ACCEPTED' | 'INVALID_REQUEST' | 'INVALID_CREDENTIALS' | 'NOT_FOUND' | 'CONFLICT' | 'FAILURE'
export type AccountRole = 'STUDENT' | 'ADMIN'

export class SearchAnswer {
  status: ExecutionStatus = 'FAILURE'
  page = 0
  size = 12
  totalElements = 0
}

export class LoginSession {
  accessToken = ''
  expiresAt = 0
  userId = ''
  role: AccountRole = 'STUDENT'
  email = ''
}
