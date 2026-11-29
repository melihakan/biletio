import { Request } from '../../utils/request'
import type { RegisterAnswer, RegisterRequest } from './Model'

export const register = async (params: RegisterRequest) => {
  let res = await Request.post<RegisterAnswer>('/api/v1/auth/register', params, { authenticated: false })

  return res;
}
