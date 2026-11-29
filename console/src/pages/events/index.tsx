import {useState} from 'react'
import {Button} from 'antd'
import {ReloadOutlined} from '@ant-design/icons'
import ExplorerContainer from '../../customComponents/explorerContainer/ExplorerContainer'
import Pagination from '../../customComponents/pagination/Pagination'
import {useSearch} from '../../hooks/useSearch'
import {EventSearchRequest} from './Model'
import {searchEvents} from './Service'
import EventListComponent from './components/EventListComponent'

const Index = () => {
    const [filter, setFilter] = useState(() => new EventSearchRequest())
    const {answer, loading, error, refresh} = useSearch(filter, searchEvents)
    const handlePageChange = (page: number) => setFilter({pagingContext: {...filter.pagingContext, page}})
    const listComponent = <EventListComponent events={answer?.events ?? []}/>
    const listTitleComponent = <Button icon={<ReloadOutlined/>} onClick={refresh} loading={loading}>Yenile</Button>
    return <ExplorerContainer title="Kampüste neler var?"
                              description="Birlikte keşfet, yeni insanlarla tanış. Bir sonraki planını burada bul."
                              listComponent={listComponent} listComponentTitle={listTitleComponent} loading={loading}
                              error={error} onRetry={refresh}
                              paginationComponent={<Pagination {...filter.pagingContext}
                                                               totalElements={answer?.totalElements ?? 0}
                                                               onChange={handlePageChange}/>}/>
}

export default Index
