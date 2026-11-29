import {useEffect, useState} from 'react'
import {Alert, Button, Card, Descriptions, Empty, Result, Space, Typography} from 'antd'
import {ArrowLeftOutlined, LoadingOutlined, ReloadOutlined} from '@ant-design/icons'
import TicketStateTag from '../../customComponents/ticketStateTag/TicketStateTag'
import ExplorerContainer from '../../customComponents/explorerContainer/ExplorerContainer'
import {dateTime, errorMessage, money} from '../../utils/format'
import {isPending} from '../../models/ticket'
import {TicketGetAnswer, TicketGetRequest} from './Model'
import {getTicket} from './Service'

interface IndexProps {
    ticketId: number
}

const Index = (props: IndexProps) => {
    const {ticketId} = props
    const [answer, setAnswer] = useState<TicketGetAnswer>()
    const [error, setError] = useState('')
    const [loading, setLoading] = useState(true)
    const [revision, setRevision] = useState(0)
    useEffect(() => {
        const controller = new AbortController()
        let timeout: number | undefined
        const deadline = Date.now() + 120000
        setLoading(true)
        setError('')
        const load = async () => {
            try {
                const response = await getTicket(Object.assign(new TicketGetRequest(), {ticketId}), controller.signal)
                if (controller.signal.aborted) return
                setAnswer(response)
                if (response.ticket && isPending(response.ticket.state)) {
                    if (Date.now() < deadline) timeout = window.setTimeout(load, 2000)
                    else setError('İşlemin devam ediyor. Durumu yenileyebilir veya daha sonra Biletlerim ekranından kontrol edebilirsin.')
                }
            } catch (reason) {
                if (!controller.signal.aborted) setError(errorMessage(reason))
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
    const listComponent = ticket ?
        <Card className="ticket-detail" title={'Bilet #' + ticket.id} extra={<TicketStateTag state={ticket.state}/>}>
            <Result status={ticket.state === 'CONFIRMED' ? 'success' : ticket.state === 'FAILED' ? 'error' : 'info'}
                    icon={isPending(ticket.state) ? <LoadingOutlined spin/> : undefined}
                    title={ticket.state === 'CONFIRMED' ? 'Biletin onaylandı.' : ticket.state === 'FAILED' ? 'Bilet oluşturulamadı.' : 'Talebin işleniyor.'}
                    subTitle={ticket.state === 'CONFIRMED' ? 'Etkinlikte görüşmek üzere!' : ticket.state === 'FAILED' ? ticket.failureReason === 'PAYMENT_FAILED' ? 'Ödeme tamamlanamadı. Ayrılan kontenjan geri verildi.' : 'Etkinlik bulunamadı, başladı veya kontenjan doldu.' : 'İşlem sonuçlandığında bu ekran otomatik güncellenecek.'}/>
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
