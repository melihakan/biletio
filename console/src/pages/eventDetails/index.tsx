import {useEffect, useRef, useState} from 'react'
import {Alert, Button, Card, Col, Descriptions, Empty, Row, Statistic, Tag, Typography} from 'antd'
import {ArrowLeftOutlined, ShoppingOutlined} from '@ant-design/icons'
import ExplorerContainer from '../../customComponents/explorerContainer/ExplorerContainer'
import {useSearch} from '../../hooks/useSearch'
import {getSession} from '../../utils/session'
import {dateTime, errorMessage, money, navigate} from '../../utils/format'
import {RequestError} from '../../utils/request'
import {EventGetRequest, TicketCreateRequest} from './Model'
import {createTicket, getEvent} from './Service'

interface IndexProps {
    eventId: number
}

const readPendingKey = (storageKey: string) => {
    try {
        return sessionStorage.getItem(storageKey)
    } catch {
        return null
    }
}

const storePendingKey = (storageKey: string, value: string | null) => {
    try {
        if (value) sessionStorage.setItem(storageKey, value)
        else sessionStorage.removeItem(storageKey)
    } catch {
        // A blocked browser store still permits a retry with the in-memory request key.
    }
}

const Index = (props: IndexProps) => {
    const {eventId} = props
    const [filter] = useState(() => Object.assign(new EventGetRequest(), {eventId}))
    const {answer, loading, error, refresh} = useSearch(filter, getEvent)
    const [purchasing, setPurchasing] = useState(false)
    const [purchaseError, setPurchaseError] = useState('')
    const purchaseLock = useRef(false)
    const storageKey = 'biletio.purchase.' + getSession()?.userId + '.' + eventId
    const requestKey = useRef<string | null>(readPendingKey(storageKey))
    const mounted = useRef(true)
    useEffect(() => {
        mounted.current = true
        return () => {
            mounted.current = false
        }
    }, [])
    const event = answer?.event
    const closed = event ? event.availableCapacity <= 0 || new Date(event.startsAt).getTime() <= Date.now() : true

    const handlePurchase = async () => {
        if (purchaseLock.current || (closed && !requestKey.current)) return
        purchaseLock.current = true
        setPurchasing(true)
        setPurchaseError('')
        try {
            // Keep the same purchase intent on a lost response, including a page refresh.
            if (!requestKey.current) {
                requestKey.current = crypto.randomUUID()
                storePendingKey(storageKey, requestKey.current)
            }
            const response = await createTicket(Object.assign(new TicketCreateRequest(), {eventId}), requestKey.current)
            if (!response.ticket?.id) throw new Error('Bilet yanıtı alınamadı. Aynı talebi tekrar deneyebilirsin.')
            storePendingKey(storageKey, null)
            if (mounted.current) navigate('/tickets/' + response.ticket.id)
        } catch (reason) {
            if (reason instanceof RequestError && (reason.status === 400 || reason.status === 409)) {
                requestKey.current = null
                storePendingKey(storageKey, null)
            }
            if (mounted.current) setPurchaseError(errorMessage(reason))
        } finally {
            purchaseLock.current = false
            if (mounted.current) setPurchasing(false)
        }
    }

    const listComponent = event ? <Row gutter={[24, 24]}>
        <Col xs={24} lg={15}><Card title={event.title} extra={<Tag>KAMPÜS ETKİNLİĞİ</Tag>}>
            <Descriptions column={1} items={[
                {key: 'date', label: 'Ne zaman?', children: dateTime(event.startsAt)},
                {key: 'location', label: 'Nerede?', children: event.location},
                {
                    key: 'capacity',
                    label: 'Kontenjan',
                    children: event.availableCapacity + ' / ' + event.capacity + ' yer müsait'
                },
            ]}/>
        </Card></Col>
        <Col xs={24} lg={9}><Card title="Senin yerin hazır">
            <Statistic title="Bilet fiyatı" value={event.amountMinor}
                       formatter={() => event.amountMinor === 0 ? 'Ücretsiz' : money(event.amountMinor, event.currency)}/>
            <Typography.Paragraph type="secondary" className="purchase-description">Bir talep ile bir kişilik bilet
                alınır. Biletin, kontenjan ve ödeme işlemi tamamlandığında onaylanır.</Typography.Paragraph>
            {purchaseError && <Alert className="page-alert" type="error" showIcon title={purchaseError}/>}
            <Button type="primary" block icon={<ShoppingOutlined/>} loading={purchasing} onClick={handlePurchase}
                    disabled={closed && !requestKey.current}>
                {requestKey.current ? 'Önceki talebi kontrol et' : closed ? 'Satışa kapalı' : 'Bilet al'}
            </Button>
            <Typography.Paragraph type="secondary" className="purchase-description">Sonucu Biletlerim ekranından da
                takip edebilirsin.</Typography.Paragraph>
        </Card></Col>
    </Row> : <Empty description="Etkinlik bulunamadı."/>

    return <ExplorerContainer title="Etkinlik detayları" description="Tarih, yer ve bilet bilgileri."
                              listComponentTitle={<Button icon={<ArrowLeftOutlined/>} href="#/events">Etkinliklere
                                  dön</Button>}
                              listComponent={listComponent} loading={loading} error={error} onRetry={refresh}/>
}

export default Index
