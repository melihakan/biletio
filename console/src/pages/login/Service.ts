import {Request} from '../../utils/request'
import type {LoginAnswer, LoginRequest} from './Model'

export const login = async (params: LoginRequest) => {
    let res = await Request.post<LoginAnswer>('/api/v1/auth/login', params, {authenticated: false})

    return res;
}

export const logout = async () => {
    let res = await Request.post<void>('/api/v1/auth/logout', {})

    return res;
}
