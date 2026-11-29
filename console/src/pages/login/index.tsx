import {useState} from 'react'
import {Alert, Button, Form, Input, Typography} from 'antd'
import {LoginOutlined, LockOutlined, MailOutlined} from '@ant-design/icons'
import {getSessionNotice, openSession} from '../../utils/session'
import {errorMessage, navigate} from '../../utils/format'
import {passwordByteRule} from '../../utils/validation'
import {LoginRequest} from './Model'
import {login} from './Service'

const Index = () => {
    const [loading, setLoading] = useState(false)
    const [error, setError] = useState('')
    const handleLogin = async (values: LoginRequest) => {
        if (loading) return
        setError('')
        setLoading(true)
        try {
            const request = Object.assign(new LoginRequest(), values, {email: values.email.trim()})
            const answer = await login(request)
            if (answer.status !== 'SUCCESS' || answer.tokenType !== 'Bearer' || !answer.accessToken || !Number.isInteger(answer.expiresIn) || answer.expiresIn <= 0) {
                throw new Error('Giriş yanıtı geçersiz. Lütfen tekrar dene.')
            }
            openSession(answer.accessToken, answer.expiresIn, request.email)
            navigate('/events')
        } catch (reason) {
            setError(errorMessage(reason))
        } finally {
            setLoading(false)
        }
    }

    return <section className="auth-card">
        <Typography.Text className="eyebrow">KAMPÜSÜN BİR ARAYA GELDİĞİ YER</Typography.Text>
        <Typography.Title level={1}>Tekrar merhaba.</Typography.Title>
        <Typography.Paragraph type="secondary">Bir sonraki deneyimin burada başlıyor.</Typography.Paragraph>
        {getSessionNotice() && <Alert className="page-alert" type="info" showIcon title={getSessionNotice()}/>}
        {error && <Alert className="page-alert" type="error" showIcon title={error}/>}
        <Form<LoginRequest> name="login" layout="vertical" onFinish={handleLogin} disabled={loading}
                            requiredMark={false}>
            <Form.Item name="email" label="E-posta" normalize={(value: string) => value.trim()}
                       rules={[{required: true, message: 'E-posta adresini gir.'}, {
                           type: 'email',
                           message: 'Geçerli bir e-posta adresi gir.'
                       }, {max: 254}]}>
                <Input prefix={<MailOutlined/>} type="email" autoComplete="username" maxLength={254}
                       placeholder="ornek@universite.edu.tr"/>
            </Form.Item>
            <Form.Item name="password" label="Parola"
                       rules={[{required: true, message: 'Parolanı gir.'}, passwordByteRule]}>
                <Input.Password prefix={<LockOutlined/>} autoComplete="current-password" maxLength={72}/>
            </Form.Item>
            <Button type="primary" htmlType="submit" block icon={<LoginOutlined/>} loading={loading}>Giriş yap</Button>
        </Form>
        <Typography.Paragraph className="auth-switch" type="secondary">Henüz hesabın yok mu? <Typography.Link
            href="#/register">Hesap oluştur</Typography.Link></Typography.Paragraph>
    </section>
}

export default Index
