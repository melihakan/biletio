import {Request} from '../../utils/request'
import type {UserGetAnswer, UserGetRequest, UserSearchAnswer, UserSearchRequest} from './Model'

export const searchUsers = async (params: UserSearchRequest, signal?: AbortSignal) => {
    let res = await Request.post<UserSearchAnswer>('/api/v1/users/search', params, {signal})

    return res;
}
export const getUser = async (params: UserGetRequest, signal?: AbortSignal) => {
    let res = await Request.post<UserGetAnswer>('/api/v1/users/get', params, {signal})

    return res;
}
