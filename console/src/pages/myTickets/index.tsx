import {useState} from 'react'
import {Button, Card, Empty, Table, Typography} from 'antd'
import type {TableProps} from 'antd'
import {ReloadOutlined} from '@ant-design/icons'
import ExplorerContainer from '../../customComponents/explorerContainer/ExplorerContainer'
import Pagination from '../../customComponents/pagination/Pagination'
import TicketStateTag from '../../customComponents/ticketStateTag/TicketStateTag'
import {useSearch} from '../../hooks/useSearch'
import type {TicketEntity} from '../../models/ticket'
import {dateTime, money} from '../../utils/format'
import {TicketSearchRequest} from './Model'
import {searchTickets} from './Service'

const Index = () => {
    const [filter, setFilter] = useState(() => new TicketSearchRequest())
    const {answer, loading, error, refresh} = useSearch(filter, searchTickets)
    const columns: TableProps<TicketEntity>['columns'] = [
        {
            title: 'Bilet',
            dataIndex: 'id',
            render: (id: number) => <Typography.Link href={'#/tickets/' + id}>#{id}</Typography.Link>
        },
        {
            title: 'Etkinlik',
            dataIndex: 'eventId',
            render: (id: number) => <Typography.Link href={'#/events/' + id}>Etkinlik #{id}</Typography.Link>
        },
        {
            title: 'Durum',
            key: 'state',
            render: (_value: unknown, ticket: TicketEntity) => <TicketStateTag state={ticket.state}/>
        },
        {
            title: 'Tutar',
            key: 'amount',
            render: (_value: unknown, ticket: TicketEntity) => ticket.amountMinor != null && ticket.currency ? money(ticket.amountMinor, ticket.currency) : 'Belirleniyor'
        },
        {title: 'Talep tarihi', dataIndex: 'createdAt', render: (value: string) => dateTime(value)},
        {
            title: 'İşlem',
            key: 'action',
            render: (_value: unknown, ticket: TicketEntity) => <Button
                href={'#/tickets/' + ticket.id}>Görüntüle</Button>
        },
    ]
    const listComponent = answer?.tickets.length ?
        <Table<TicketEntity> rowKey="id" columns={columns} dataSource={answer.tickets} pagination={false}
                             scroll={{x: 760}}/> :
        <Card><Empty description="Henüz bir bilet talebin bulunmuyor."><Button type="primary" href="#/events">Etkinlikleri
            keşfet</Button></Empty></Card>
    return <ExplorerContainer title="Biletlerim" description="Planların, biletlerin ve devam eden taleplerin bir arada."
                              listComponentTitle={<Button icon={<ReloadOutlined/>} onClick={refresh}
                                                          loading={loading}>Yenile</Button>}
                              listComponent={listComponent} loading={loading} error={error} onRetry={refresh}
                              paginationComponent={<Pagination {...filter.pagingContext}
                                                               totalElements={answer?.totalElements ?? 0}
                                                               onChange={page => setFilter({
                                                                   pagingContext: {
                                                                       ...filter.pagingContext,
                                                                       page
                                                                   }
                                                               })}/>}/>
}

export default Index
