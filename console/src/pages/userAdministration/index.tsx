import {useEffect, useState} from 'react'
import {Alert, Button, Descriptions, Form, Input, Select, Skeleton, Table, Tag} from 'antd'
import type {TableProps} from 'antd'
import {ReloadOutlined, SearchOutlined} from '@ant-design/icons'
import ExplorerContainer from '../../customComponents/explorerContainer/ExplorerContainer'
import Pagination from '../../customComponents/pagination/Pagination'
import Dialog from '../../customComponents/dialog/Dialog'
import {useSearch} from '../../hooks/useSearch'
import {errorMessage} from '../../utils/format'
import {UserEntity, UserGetRequest, UserSearchRequest} from './Model'
import type {UserFilter} from './Model'
import {getUser, searchUsers} from './Service'

const Index = () => {
    const [filter, setFilter] = useState(() => new UserSearchRequest())
    const [selectedId, setSelectedId] = useState<number>()
    const [selectedUser, setSelectedUser] = useState<UserEntity>()
    const [detailError, setDetailError] = useState('')
    const {answer, loading, error, refresh} = useSearch(filter, searchUsers)
    useEffect(() => {
        if (selectedId == null) return
        const controller = new AbortController()
        setSelectedUser(undefined)
        setDetailError('')
        getUser(Object.assign(new UserGetRequest(), {userId: selectedId}), controller.signal)
            .then(result => {
                if (!controller.signal.aborted) setSelectedUser(result.user)
            })
            .catch(reason => {
                if (!controller.signal.aborted) setDetailError(errorMessage(reason))
            })
        return () => controller.abort()
    }, [selectedId])
    const handleSearchClick = (values: UserFilter) => {
        const request = new UserSearchRequest()
        request.filter.email = values.email?.trim() || undefined
        request.filter.role = values.role
        setFilter(request)
    }
    const filterComponent = <Form<UserFilter> name="userSearch" layout="inline" className="filter-form"
                                              onFinish={handleSearchClick} disabled={loading}>
        <Form.Item name="email" label="E-posta" rules={[{max: 254}]}><Input maxLength={254}
                                                                            placeholder="E-posta ile ara"
                                                                            allowClear/></Form.Item>
        <Form.Item name="role" label="Rol"><Select allowClear placeholder="Tüm roller" className="filter-select"
                                                   options={[{value: 'STUDENT', label: 'Öğrenci'}, {
                                                       value: 'ADMIN',
                                                       label: 'Yönetici'
                                                   }]}/></Form.Item>
        <Form.Item><Button type="primary" htmlType="submit" icon={<SearchOutlined/>}
                           loading={loading}>Ara</Button></Form.Item>
    </Form>
    const columns: TableProps<UserEntity>['columns'] = [
        {title: 'Kullanıcı', dataIndex: 'id', render: (id: number) => '#' + id},
        {title: 'E-posta', dataIndex: 'email'},
        {
            title: 'Rol',
            key: 'role',
            render: (_value: unknown, user: UserEntity) => <Tag
                color={user.role === 'ADMIN' ? 'blue' : 'default'}>{user.role === 'ADMIN' ? 'Yönetici' : 'Öğrenci'}</Tag>
        },
        {
            title: 'İşlem',
            key: 'action',
            render: (_value: unknown, user: UserEntity) => <Button type="link" onClick={() => {
                setSelectedUser(undefined);
                setDetailError('');
                setSelectedId(user.id)
            }}>İncele</Button>
        },
    ]
    const listComponent = <Table<UserEntity> rowKey="id" columns={columns} dataSource={answer?.users ?? []}
                                             pagination={false} scroll={{x: 600}}
                                             locale={{emptyText: 'Arama ölçütlerine uygun kullanıcı bulunamadı.'}}/>
    return <>
        <ExplorerContainer title="Kullanıcılar" description="Kayıtlı hesapları görüntüle ve rollerine göre ara."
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
        {selectedId != null && <Dialog title="Kullanıcı bilgileri" onClose={() => setSelectedId(undefined)}>
            {detailError ? <Alert type="error" showIcon title={detailError}/> : selectedUser ?
                <Descriptions bordered column={1} items={[
                    {key: 'id', label: 'Kullanıcı kimliği', children: '#' + selectedUser.id},
                    {key: 'email', label: 'E-posta', children: selectedUser.email},
                    {key: 'role', label: 'Rol', children: selectedUser.role === 'ADMIN' ? 'Yönetici' : 'Öğrenci'},
                ]}/> : <Skeleton active paragraph={{rows: 3}}/>}
        </Dialog>}
    </>
}

export default Index
