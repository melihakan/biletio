export class LoginRequest {
    email = ''
    password = ''
}

export class LoginAnswer {
    status = ''
    accessToken = ''
    tokenType = ''
    expiresIn = 0
}
