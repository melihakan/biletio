import {useState} from 'react'
import {Alert, Col, DatePicker, Form, Input, InputNumber, Modal, Row, Select} from 'antd'
import dayjs from 'dayjs'
import type {EventEntity} from '../../../models/event'
import {errorMessage} from '../../../utils/format'
import {RequestError} from '../../../utils/request'
import {EventCreateRequest} from '../Model'
import type {EventFormValues} from '../Model'

interface EventFormComponentProps {
    event?: EventEntity;
    onSave: (request: EventCreateRequest) => Promise<void>;
    onClose: () => void
}

const EventFormComponent = (props: EventFormComponentProps) => {
    const {event: selected, onSave, onClose} = props
    const [form] = Form.useForm<EventFormValues>()
    const [loading, setLoading] = useState(false)
    const [error, setError] = useState('')
    const handleSubmit = async (values: EventFormValues) => {
        if (loading) return
        setError('')
        const amountMinor = Math.round(values.price * 100)
        if (!Number.isSafeInteger(amountMinor) || amountMinor < 0) {
            setError('Geçerli bir fiyat gir.');
            return
        }
        const request = Object.assign(new EventCreateRequest(), {
            title: values.title.trim(), location: values.location.trim(),
            startsAt: values.startsAt.toISOString(), capacity: values.capacity, amountMinor, currency: values.currency
        })
        setLoading(true)
        try {
            await onSave(request)
        } catch (reason) {
            setError(reason instanceof RequestError && reason.status === 409 ? 'Kontenjan, ayrılmış bilet sayısının altına düşürülemez.' : errorMessage(reason))
        } finally {
            setLoading(false)
        }
    }
    const currencies = Array.from(new Set(['TRY', 'USD', 'EUR', ...(selected ? [selected.currency] : [])]))
    return <Modal open centered title={selected ? 'Etkinliği düzenle' : 'Yeni etkinlik'} onCancel={() => {
        if (!loading) onClose()
    }}
                  onOk={() => form.submit()} okText="Kaydet" cancelText="Vazgeç" confirmLoading={loading}
                  cancelButtonProps={{disabled: loading}}
                  closable={!loading} keyboard={!loading} mask={{closable: !loading}} destroyOnHidden>
        {error && <Alert className="page-alert" type="error" showIcon title={error}/>}
        <Form<EventFormValues> name="eventEditor" form={form} layout="vertical" preserve={false} disabled={loading}
                               onFinish={handleSubmit}
                               initialValues={{
                                   title: selected?.title ?? '',
                                   location: selected?.location ?? '',
                                   startsAt: selected ? dayjs(selected.startsAt) : undefined,
                                   capacity: selected?.capacity ?? 1,
                                   price: (selected?.amountMinor ?? 0) / 100,
                                   currency: selected?.currency ?? 'TRY'
                               }}>
            <Form.Item name="title" label="Etkinlik adı"
                       rules={[{required: true, whitespace: true, message: 'Etkinlik adını gir.'}, {max: 200}]}><Input
                maxLength={200}/></Form.Item>
            <Form.Item name="location" label="Yer"
                       rules={[{required: true, whitespace: true, message: 'Etkinlik yerini gir.'}, {max: 250}]}><Input
                maxLength={250}/></Form.Item>
            <Form.Item name="startsAt" label="Tarih ve saat" extra="Cihazının yerel saat dilimine göre kaydedilir."
                       rules={[
                           {required: true, message: 'Tarih ve saat seç.'},
                           {
                               validator: (_rule, value: EventFormValues['startsAt'] | undefined) => !value || (value.isValid() && value.isAfter(dayjs()))
                                   ? Promise.resolve() : Promise.reject(new Error('Gelecekte bir tarih ve saat seç.'))
                           },
                       ]}><DatePicker showTime={{format: 'HH:mm'}} format="DD.MM.YYYY HH:mm"
                                      needConfirm={false} showNow={false}
                                      className="full-width-control"
                                      disabledDate={value => value.isBefore(dayjs().startOf('day'))}/></Form.Item>
            <Row gutter={16}><Col xs={24} sm={12}><Form.Item name="capacity" label="Toplam kontenjan" rules={[{
                required: true,
                message: 'Kontenjanı gir.'
            }, {type: 'integer', min: 1, max: 2147483647, message: 'Geçerli bir pozitif kontenjan gir.'}]}><InputNumber
                min={1} max={2147483647} precision={0} className="full-width-control"/></Form.Item></Col>
                <Col xs={24} sm={12}><Form.Item name="currency" label="Para birimi" rules={[{required: true}]}><Select
                    options={currencies.map(value => ({value, label: value}))}/></Form.Item></Col></Row>
            <Form.Item name="price" label="Bilet fiyatı" extra="Ücretsiz etkinlikler için 0 gir."
                       rules={[{required: true, message: 'Fiyatı gir.'}, {
                           type: 'number',
                           min: 0,
                           max: 90071992547409,
                           message: 'Geçerli bir fiyat gir.'
                       }]}>
                <InputNumber min={0} max={90071992547409} precision={2} step={0.01} decimalSeparator=","
                             className="full-width-control"/>
            </Form.Item>
        </Form>
    </Modal>
}

export default EventFormComponent
