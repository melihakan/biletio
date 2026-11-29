import {useState} from 'react'
import {Alert, App, Button, Flex, Modal, Space, Typography} from 'antd'
import {DeleteOutlined, EditOutlined, PlusOutlined, ReloadOutlined} from '@ant-design/icons'
import ExplorerContainer from '../../customComponents/explorerContainer/ExplorerContainer'
import Pagination from '../../customComponents/pagination/Pagination'
import type {EventEntity} from '../../models/event'
import {useSearch} from '../../hooks/useSearch'
import {errorMessage} from '../../utils/format'
import {RequestError} from '../../utils/request'
import {EventCreateRequest, EventDeleteRequest, EventSearchRequest, EventUpdateRequest} from './Model'
import {createEvent, deleteEvent, searchEvents, updateEvent} from './Service'
import EventListComponent from './components/EventListComponent'
import EventFormComponent from './components/EventFormComponent'

const Index = () => {
    const {message} = App.useApp()
    const [filter, setFilter] = useState(() => new EventSearchRequest())
    const [selectedEvent, setSelectedEvent] = useState<EventEntity>()
    const [editor, setEditor] = useState<'create' | 'update' | null>(null)
    const [confirmDelete, setConfirmDelete] = useState(false)
    const [deleting, setDeleting] = useState(false)
    const [deleteError, setDeleteError] = useState('')
    const {answer, loading, error, refresh} = useSearch(filter, searchEvents)
    const handleActionPerformed = (notice: string) => {
        setSelectedEvent(undefined)
        void message.success(notice)
        refresh()
    }
    const handleSave = async (request: EventCreateRequest) => {
        if (editor === 'update' && selectedEvent) await updateEvent(Object.assign(new EventUpdateRequest(), {
            eventId: selectedEvent.id,
            event: request
        }))
        else await createEvent(request)
        setEditor(null)
        handleActionPerformed('Etkinlik kaydedildi.')
    }
    const handleDelete = async () => {
        if (!selectedEvent || deleting) return
        setDeleting(true)
        setDeleteError('')
        try {
            await deleteEvent(Object.assign(new EventDeleteRequest(), {eventId: selectedEvent.id}))
            setConfirmDelete(false)
            handleActionPerformed('Etkinlik silindi.')
        } catch (reason) {
            setDeleteError(reason instanceof RequestError && reason.status === 409 ? 'Rezervasyon geçmişi bulunan etkinlik silinemez.' : errorMessage(reason))
        } finally {
            setDeleting(false)
        }
    }
    const listTitleComponent = <Button type="primary" icon={<PlusOutlined/>} onClick={() => setEditor('create')}>Yeni
        etkinlik</Button>
    const filterComponent = <Flex justify="space-between" align="center" gap="middle" wrap>
        <Typography.Text
            type="secondary">{selectedEvent ? selectedEvent.title + ' seçildi' : 'Düzenlemek için bir etkinlik seç.'}</Typography.Text>
        <Space wrap><Button icon={<EditOutlined/>} disabled={!selectedEvent || loading}
                            onClick={() => setEditor('update')}>Düzenle</Button>
            <Button danger icon={<DeleteOutlined/>} disabled={!selectedEvent || loading} onClick={() => {
                setDeleteError('');
                setConfirmDelete(true)
            }}>Sil</Button>
            <Button icon={<ReloadOutlined/>} loading={loading} onClick={() => {
                setSelectedEvent(undefined);
                refresh()
            }}>Yenile</Button></Space>
    </Flex>
    const listComponent = <EventListComponent events={answer?.events ?? []} selectedEvent={selectedEvent}
                                              onSelect={setSelectedEvent}/>
    return <>
        <ExplorerContainer title="Etkinlik yönetimi"
                           description="Kampüs takvimini oluştur, etkinlik ve kontenjan bilgilerini yönet."
                           filterComponent={filterComponent} listComponentTitle={listTitleComponent}
                           listComponent={listComponent} loading={loading} error={error} onRetry={refresh}
                           paginationComponent={<Pagination {...filter.pagingContext}
                                                            totalElements={answer?.totalElements ?? 0}
                                                            onChange={page => {
                                                                setSelectedEvent(undefined);
                                                                setFilter({
                                                                    pagingContext: {
                                                                        ...filter.pagingContext,
                                                                        page
                                                                    }
                                                                })
                                                            }}/>}/>
        {editor && <EventFormComponent key={editor + (selectedEvent?.id ?? '')}
                                       event={editor === 'update' ? selectedEvent : undefined} onSave={handleSave}
                                       onClose={() => setEditor(null)}/>}
        <Modal open={confirmDelete} centered title="Etkinliği sil" onCancel={() => {
            if (!deleting) setConfirmDelete(false)
        }} onOk={handleDelete}
               okText="Etkinliği sil" cancelText="Vazgeç" okButtonProps={{danger: true}}
               cancelButtonProps={{disabled: deleting}} confirmLoading={deleting}
               closable={!deleting} keyboard={!deleting} mask={{closable: !deleting}}>
            <Typography.Paragraph><Typography.Text strong>{selectedEvent?.title}</Typography.Text> etkinliğini silmek
                istediğine emin misin? Bu işlem geri alınamaz.</Typography.Paragraph>
            {deleteError && <Alert type="error" showIcon title={deleteError}/>}
        </Modal>
    </>
}

export default Index
