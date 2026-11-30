import {useEffect, useState} from 'react'
import {Alert, Button, Card, Descriptions, Empty, Result, Space, Typography} from 'antd'
import {ArrowLeftOutlined, LoadingOutlined, ReloadOutlined, CreditCardOutlined} from '@ant-design/icons'
import TicketStateTag from '../../customComponents/ticketStateTag/TicketStateTag'
import ExplorerContainer from '../../customComponents/explorerContainer/ExplorerContainer'
import {dateTime, errorMessage, money} from '../../utils/format'
import type {TicketState} from '../../models/ticket'
import {isPending} from '../../models/ticket'
import {TicketGetAnswer, TicketGetRequest, PaymentCheckoutRequest} from './Model'
import {getTicket, getPaymentCheckout} from './Service'

interface IndexProps {
    ticketId: number
}

const Index = (props: IndexProps) => {
    const {ticketId} = props
    const [answer, setAnswer] = useState<TicketGetAnswer>()
    const [error, setError] = useState('')
    const [loading, setLoading] = useState(true)
    const [revision, setRevision] = useState(0)
    const [now, setNow] = useState(Date.now())
    const [checkoutUrl, setCheckoutUrl] = useState('')
    const [checkoutLoading, setCheckoutLoading] = useState(false)
    const [checkoutError, setCheckoutError] = useState('')
    useEffect(() => {
        if (answer?.ticket?.state !== 'PENDING_PAYMENT') return
        setNow(Date.now())
        const interval = window.setInterval(() => setNow(Date.now()), 1000)
        return () => window.clearInterval(interval)
    }, [answer?.ticket?.state])
    useEffect(() => {
        const controller = new AbortController()
        let timeout: number | undefined
        const deadline = Date.now() + 600000
        setLoading(true)
        setError('')
        const load = async () => {
            try {
                const response = await getTicket(Object.assign(new TicketGetRequest(), {ticketId}), controller.signal)
                if (controller.signal.aborted) return
                setAnswer(response)
                setError('')
                if (response.ticket && isPending(response.ticket.state)) {
                    if (Date.now() < deadline) timeout = window.setTimeout(load, 2000)
                    else setError('İşlemin devam ediyor. Durumu yenileyebilir veya daha sonra Biletlerim ekranından kontrol edebilirsin.')
                }
            } catch (reason) {
                if (!controller.signal.aborted) {
                    setError(errorMessage(reason))
                    if (Date.now() < deadline) timeout = window.setTimeout(load, 3000)
                }
            } finally {
                if (!controller.signal.aborted) setLoading(false)
            }
        }
        void load()
        return () => {
            controller.abort();
            window.clearTimeout(timeout)
        }
    }, [ticketId, revision])
    const ticket = answer?.ticket
    const remainingSeconds = ticket?.expiresAt ? Math.max(0, Math.ceil((Date.parse(ticket.expiresAt) - now) / 1000)) : 0
    const remainingTime = Math.floor(remainingSeconds / 60) + ':' + String(remainingSeconds % 60).padStart(2, '0')
    const handleCheckout = async () => {
        if (checkoutLoading) return
        setCheckoutLoading(true)
        setCheckoutError('')
        try {
            let res = await getPaymentCheckout(Object.assign(new PaymentCheckoutRequest(), {ticketId}))
            setCheckoutUrl(res.checkoutUrl)
        } catch (reason) {
            setCheckoutError(errorMessage(reason))
        } finally {
            setCheckoutLoading(false)
        }
    }
    const failureMessages = {
        PAYMENT_FAILED: 'Ödeme tamamlanamadı. Ayrılan kontenjan geri verildi.',
        RESERVATION_EXPIRED: '5 dakikalık ödeme süresi doldu. Ayrılan kontenjan geri verildi.',
        CAPACITY_REJECTED: 'Etkinlik bulunamadı, başladı veya kontenjan doldu.',
    }
    const stateTitles: Record<TicketState, string> = {
        PENDING_RESERVATION: 'Talebin işleniyor.',
        PENDING_PAYMENT: 'Kontenjanın senin için ayrıldı.',
        RELEASING_CAPACITY: 'Rezervasyon kapatılıyor.',
        CONFIRMED: 'Biletin onaylandı.',
        FAILED: 'Bilet oluşturulamadı.',
    }
    const stateDescriptions: Record<TicketState, string> = {
        PENDING_RESERVATION: 'Kontenjan ayrılıyor. Sonuç bu ekranda otomatik güncellenecek.',
        PENDING_PAYMENT: 'Kontenjanın ayrıldı. Süre dolmadan iyzico Sandbox sayfasından ödemeni tamamla.',
        RELEASING_CAPACITY: 'Rezervasyon kapatılıyor ve kontenjan geri veriliyor.',
        CONFIRMED: 'Etkinlikte görüşmek üzere!',
        FAILED: ticket?.failureReason ? failureMessages[ticket.failureReason] : 'İşlem tamamlanamadı.',
    }
    const listComponent = ticket ?
        <Card className="ticket-detail" title={'Bilet #' + ticket.id} extra={<TicketStateTag state={ticket.state}/>}>
            <Result status={ticket.state === 'CONFIRMED' ? 'success' : ticket.state === 'FAILED' ? 'error' : 'info'}
                    icon={isPending(ticket.state) ? <LoadingOutlined spin/> : undefined}
                    title={stateTitles[ticket.state]}
                    subTitle={stateDescriptions[ticket.state]}/>
            {ticket.state === 'PENDING_PAYMENT' && <Space orientation="vertical" className="page-alert full-width-control">
                <Typography.Title level={3} role="timer" aria-label="Kalan ödeme süresi">Kalan süre {remainingTime}</Typography.Title>
                {remainingSeconds > 0 ? checkoutUrl
                    ? <Button type="primary" icon={<CreditCardOutlined/>} href={checkoutUrl} target="_blank" rel="noopener noreferrer">iyzico ödeme sayfasını aç</Button>
                    : <Button type="primary" icon={<CreditCardOutlined/>} onClick={handleCheckout} loading={checkoutLoading}>Ödeme sayfasını hazırla</Button>
                    : <Alert type="warning" showIcon title="Ödeme süresi doldu. Kontenjan iadesi bekleniyor."/>}
                {checkoutUrl && remainingSeconds > 0 && <Typography.Paragraph type="secondary">Ödeme yeni sekmede açılır. Sonucu bu sekmeden takip edebilirsin.</Typography.Paragraph>}
                {checkoutError && <Alert type="error" showIcon title={checkoutError}/>}
            </Space>}
            <Descriptions bordered column={1} items={[
                {
                    key: 'event',
                    label: 'Etkinlik',
                    children: <Typography.Link href={'#/events/' + ticket.eventId}>Etkinlik
                        #{ticket.eventId}</Typography.Link>
                },
                {
                    key: 'amount',
                    label: 'Tutar',
                    children: ticket.amountMinor != null && ticket.currency ? money(ticket.amountMinor, ticket.currency) : 'Belirleniyor'
                },
                {key: 'created', label: 'Talep tarihi', children: dateTime(ticket.createdAt)},
                {key: 'updated', label: 'Son güncelleme', children: dateTime(ticket.updatedAt)},
            ]}/>
            {ticket.state === 'FAILED' &&
                <Button className="detail-action" type="primary" href={'#/events/' + ticket.eventId}>Etkinliği
                    incele</Button>}
        </Card> : <Empty description="Bilet bulunamadı."/>
    return <section>
        {error && answer && <Alert className="page-alert" type="warning" showIcon title={error}/>}
        <ExplorerContainer title="Bilet detayları" description="Bilet talebinin güncel durumunu takip et."
                           listComponentTitle={<Space wrap><Button icon={<ArrowLeftOutlined/>}
                                                                   href="#/tickets">Biletlerim</Button><Button
                               icon={<ReloadOutlined/>} onClick={() => setRevision(value => value + 1)}
                               loading={loading}>Yenile</Button></Space>}
                           listComponent={listComponent} loading={loading} error={answer ? '' : error}
                           onRetry={() => setRevision(value => value + 1)}/>
    </section>
}

export default Index
