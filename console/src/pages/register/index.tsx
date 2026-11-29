import {useState} from 'react'
import {Alert, Button, Form, Input, Result, Typography} from 'antd'
import {UserAddOutlined} from '@ant-design/icons'
import {errorMessage} from '../../utils/format'
import {RequestError} from '../../utils/request'
import {passwordByteRule} from '../../utils/validation'
import {RegisterRequest} from './Model'
import {register} from './Service'

interface RegisterFormValues extends RegisterRequest {
    passwordRepeat: string
}

const Index = () => {
    const [form] = Form.useForm<RegisterFormValues>()
    const [loading, setLoading] = useState(false)
    const [error, setError] = useState('')
    const [created, setCreated] = useState(false)
    const handleRegister = async (values: RegisterFormValues) => {
        if (loading) return
        setError('')
        setLoading(true)
        try {
            await register(Object.assign(new RegisterRequest(), {
                email: values.email.trim(),
                password: values.password
            }))
            form.resetFields()
            setCreated(true)
        } catch (reason) {
            setError(reason instanceof RequestError && reason.status === 409 ? 'Bu e-posta adresiyle zaten bir hesap var.' : errorMessage(reason))
        } finally {
            setLoading(false)
        }
    }
    return <section className="auth-card">
        <Typography.Text className="eyebrow">BİLETİO’YA KATIL</Typography.Text>
        <Typography.Title level={1}>Yeni deneyimlere açıl.</Typography.Title>
        <Typography.Paragraph type="secondary">Hesabını oluştur, kampüsteki etkinlikleri keşfet.</Typography.Paragraph>
        {created ? <Result status="success" title="Hesabın oluşturuldu."
                           extra={<Button type="primary" href="#/login">Giriş yap</Button>}/> : <>
            {error && <Alert className="page-alert" type="error" showIcon title={error}/>}
            <Form<RegisterFormValues> name="register" form={form} layout="vertical" onFinish={handleRegister}
                                      disabled={loading} requiredMark={false}>
                <Form.Item name="email" label="E-posta" normalize={(value: string) => value.trim()}
                           rules={[{required: true, message: 'E-posta adresini gir.'}, {
                               type: 'email',
                               message: 'Geçerli bir e-posta adresi gir.'
                           }, {max: 254}]}>
                    <Input type="email" autoComplete="username" maxLength={254}/>
                </Form.Item>
                <Form.Item name="password" label="Parola" rules={[{required: true, message: 'Parolanı gir.'}, {
                    min: 6,
                    message: 'En az 6 karakter kullan.'
                }, passwordByteRule]}>
                    <Input.Password autoComplete="new-password" maxLength={72}/>
                </Form.Item>
                <Form.Item name="passwordRepeat" label="Parola tekrar" dependencies={['password']} rules={[
                    {required: true, message: 'Parolanı tekrar gir.'},
                    ({getFieldValue}) => ({
                        validator: (_rule, value) => !value || getFieldValue('password') === value
                            ? Promise.resolve() : Promise.reject(new Error('Parolalar eşleşmiyor.'))
                    }),
                ]}><Input.Password autoComplete="new-password" maxLength={72}/></Form.Item>
                <Button type="primary" htmlType="submit" block icon={<UserAddOutlined/>} loading={loading}>Hesap
                    oluştur</Button>
            </Form>
        </>}
        <Typography.Paragraph className="auth-switch" type="secondary">Zaten hesabın var mı? <Typography.Link
            href="#/login">Giriş yap</Typography.Link></Typography.Paragraph>
    </section>
}

export default Index
