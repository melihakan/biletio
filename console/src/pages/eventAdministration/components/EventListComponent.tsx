import {Table, Typography} from 'antd'
import type {TableProps} from 'antd'
import type {EventEntity} from '../../../models/event'
import {dateTime, money} from '../../../utils/format'

interface EventListComponentProps {
    events: EventEntity[];
    selectedEvent?: EventEntity;
    onSelect: (event: EventEntity) => void
}

const EventListComponent = (props: EventListComponentProps) => {
    const {events, selectedEvent, onSelect} = props
    const columns: TableProps<EventEntity>['columns'] = [
        {
            title: 'Etkinlik',
            key: 'event',
            render: (_value: unknown, event: EventEntity) => <><Typography.Text
                strong>{event.title}</Typography.Text><br/><Typography.Text type="secondary">{event.location} ·
                #{event.id}</Typography.Text></>
        },
        {title: 'Tarih', dataIndex: 'startsAt', render: (value: string) => dateTime(value)},
        {
            title: 'Kontenjan',
            key: 'capacity',
            render: (_value: unknown, event: EventEntity) => event.availableCapacity + ' / ' + event.capacity + ' müsait'
        },
        {
            title: 'Fiyat',
            key: 'price',
            render: (_value: unknown, event: EventEntity) => money(event.amountMinor, event.currency)
        },
    ]
    return <Table<EventEntity> rowKey="id" columns={columns} dataSource={events} pagination={false} scroll={{x: 760}}
                               locale={{emptyText: 'Henüz bir etkinlik bulunmuyor.'}}
                               rowSelection={{
                                   type: 'radio',
                                   selectedRowKeys: selectedEvent ? [selectedEvent.id] : [],
                                   onChange: (_keys, rows) => {
                                       if (rows[0]) onSelect(rows[0])
                                   }
                               }}/>
}

export default EventListComponent
