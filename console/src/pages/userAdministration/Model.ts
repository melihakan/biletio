import {PagingContext, SearchAnswer} from '../../models/general'
import type {AccountRole} from '../../models/general'

export class UserEntity {
    id = 0;
    email = '';
    role: AccountRole = 'STUDENT'
}

export class UserFilter {
    email?: string;
    role?: AccountRole
}

export class UserSearchRequest {
    filter = new UserFilter();
    pagingContext = new PagingContext()
}

export class UserSearchAnswer extends SearchAnswer {
    users: UserEntity[] = []
}

export class UserGetRequest {
    userId = 0
}

export class UserGetAnswer {
    status = '';
    user?: UserEntity
}
