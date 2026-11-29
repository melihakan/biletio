import {useState} from 'react'
import {Button, Descriptions, Form, Input, InputNumber, Select, Table, Typography} from 'antd'
import type {TableProps} from 'antd'
import {ReloadOutlined, SearchOutlined} from '@ant-design/icons'
import ExplorerContainer from '../../customComponents/explorerContainer/ExplorerContainer'
import Pagination from '../../customComponents/pagination/Pagination'
import Dialog from '../../customComponents/dialog/Dialog'
import TicketStateTag from '../../customComponents/ticketStateTag/TicketStateTag'
import {useSearch} from '../../hooks/useSearch'
import {dateTime, money} from '../../utils/format'
import {ticketStateLabels} from '../../models/ticket'
import {AdminTicketEntity, TicketSearchRequest} from './Model'
import type {TicketFilter} from './Model'
import {searchTickets} from './Service'

const Index = () => {
    const [filter, setFilter] = useState(() => new TicketSearchRequest())
    const [selectedTicket, setSelectedTicket] = useState<AdminTicketEntity>()
    const {answer, loading, error, refresh} = useSearch(filter, searchTickets)
    const handleSearchClick = (values: TicketFilter) => {
        const request = new TicketSearchRequest()
        request.filter.eventId = values.eventId ?? undefined
        request.filter.buyerId = values.buyerId?.trim() || undefined
        request.filter.state = values.state
        setFilter(request)
    }
    const filterComponent = <Form<TicketFilter> name="ticketSearch" layout="inline" className="filter-form"
                                                onFinish={handleSearchClick} disabled={loading}>
        <Form.Item name="eventId" label="Etkinlik no" rules={[{
            type: 'integer',
            min: 1,
            max: Number.MAX_SAFE_INTEGER,
            message: 'Geçerli bir etkinlik no gir.'
        }]}><InputNumber min={1} max={Number.MAX_SAFE_INTEGER} precision={0} placeholder="Tümü"/></Form.Item>
        <Form.Item name="buyerId" label="Kullanıcı no" rules={[{max: 255}]}><Input maxLength={255}
                                                                                   placeholder="Tüm kullanıcılar"
                                                                                   allowClear/></Form.Item>
        <Form.Item name="state" label="Durum"><Select allowClear placeholder="Tüm durumlar" className="filter-select"
                                                      options={Object.entries(ticketStateLabels).map(([value, label]) => ({
                                                          value,
                                                          label
                                                      }))}/></Form.Item>
        <Form.Item><Button type="primary" htmlType="submit" icon={<SearchOutlined/>}
                           loading={loading}>Ara</Button></Form.Item>
    </Form>
    const columns: TableProps<AdminTicketEntity>['columns'] = [
        {title: 'Bilet', key: 'id', render: (_value: unknown, record: AdminTicketEntity) => '#' + record.ticket.id},
        {
            title: 'Etkinlik',
            key: 'event',
            render: (_value: unknown, record: AdminTicketEntity) => <Typography.Link
                href={'#/events/' + record.ticket.eventId}>#{record.ticket.eventId}</Typography.Link>
        },
        {title: 'Kullanıcı', dataIndex: 'buyerId', render: (value: string) => '#' + value},
        {
            title: 'Durum',
            key: 'state',
            render: (_value: unknown, record: AdminTicketEntity) => <TicketStateTag state={record.ticket.state}/>
        },
        {
            title: 'Tutar',
            key: 'amount',
            render: (_value: unknown, record: AdminTicketEntity) => record.ticket.amountMinor != null && record.ticket.currency ? money(record.ticket.amountMinor, record.ticket.currency) : '—'
        },
        {
            title: 'Tarih',
            key: 'date',
            render: (_value: unknown, record: AdminTicketEntity) => dateTime(record.ticket.createdAt)
        },
        {
            title: 'İşlem',
            key: 'action',
            render: (_value: unknown, record: AdminTicketEntity) => <Button type="link"
                                                                            onClick={() => setSelectedTicket(record)}>İncele</Button>
        },
    ]
    const listComponent = <Table<AdminTicketEntity> rowKey={record => record.ticket.id} columns={columns}
                                                    dataSource={answer?.tickets ?? []}
                                                    pagination={false} scroll={{x: 1000}}
                                                    locale={{emptyText: 'Arama ölçütlerine uygun bilet bulunamadı.'}}/>
    return <>
        <ExplorerContainer title="Bilet yönetimi"
                           description="Tüm bilet taleplerini, ödeme sonuçlarını ve satış durumunu takip et."
                           filterComponent={filterComponent}
                           listComponentTitle={<Button icon={<ReloadOutlined/>} onClick={refresh}
                                                       loading={loading}>Yenile</Button>}
                           listComponent={listComponent} loading={loading} error={error} onRetry={refresh}
                           paginationComponent={<Pagination {...filter.pagingContext}
                                                            totalElements={answer?.totalElements ?? 0}
                                                            onChange={page => setFilter({
                                                                ...filter,
                                                                pagingContext: {...filter.pagingContext, page}
                                                            })}/>}/>
        {selectedTicket &&
            <Dialog title={'Bilet #' + selectedTicket.ticket.id} onClose={() => setSelectedTicket(undefined)}>
                <Descriptions bordered column={1} items={[
                    {key: 'state', label: 'Durum', children: <TicketStateTag state={selectedTicket.ticket.state}/>},
                    {key: 'buyer', label: 'Kullanıcı', children: '#' + selectedTicket.buyerId},
                    {key: 'event', label: 'Etkinlik', children: '#' + selectedTicket.ticket.eventId},
                    {key: 'date', label: 'Son güncelleme', children: dateTime(selectedTicket.ticket.updatedAt)},
                    ...(selectedTicket.ticket.failureReason ? [{
                        key: 'reason',
                        label: 'Başarısızlık nedeni',
                        children: selectedTicket.ticket.failureReason === 'PAYMENT_FAILED' ? 'Ödeme tamamlanamadı; kontenjan geri verildi.' : 'Kontenjan ayrılamadı.'
                    }] : []),
                ]}/>
                <Typography.Paragraph type="secondary" className="detail-action">Güncel durumu görmek için listeyi
                    yenileyebilirsin.</Typography.Paragraph>
            </Dialog>}
    </>
}

export default Index
