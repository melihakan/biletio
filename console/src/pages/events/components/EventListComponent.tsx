import {Button, Card, Empty, Flex, Tag, Typography} from 'antd'
import {ArrowUpOutlined} from '@ant-design/icons'
import type {EventEntity} from '../../../models/event'
import {dateTime, money} from '../../../utils/format'

interface EventListComponentProps {
    events: EventEntity[]
}

const EventListComponent = (props: EventListComponentProps) => {
    const {events} = props
    if (!events.length) return <Card><Empty description="Henüz yayınlanmış bir etkinlik bulunmuyor."/></Card>
    return <div className="event-grid">{events.map((event, index) => {
        const ended = new Date(event.startsAt).getTime() <= Date.now()
        const soldOut = event.availableCapacity === 0
        return <Card key={event.id} className="event-card"
                     cover={<div className={'event-art tone-' + index % 4} aria-hidden="true">
                         <span className="event-art-mark">b.</span><span className="event-art-caption">KAMPÜSTE BULUŞALIM</span>
                     </div>}>
            <Tag
                color={soldOut || ended ? 'default' : 'success'}>{ended ? 'Tarihi geçti' : soldOut ? 'Tükendi' : event.availableCapacity + ' yer kaldı'}</Tag>
            <Typography.Title level={3}><Typography.Link
                href={'#/events/' + event.id}>{event.title}</Typography.Link></Typography.Title>
            <Typography.Paragraph type="secondary">{event.location}</Typography.Paragraph>
            <Typography.Paragraph>{dateTime(event.startsAt)}</Typography.Paragraph>
            <Flex className="card-bottom" justify="space-between" align="center" gap="small" wrap>
                <Typography.Text
                    strong>{event.amountMinor === 0 ? 'Ücretsiz' : money(event.amountMinor, event.currency)}</Typography.Text>
                <Button type="link" href={'#/events/' + event.id} icon={<ArrowUpOutlined/>}>İncele</Button>
            </Flex>
        </Card>
    })}</div>
}

export default EventListComponent
