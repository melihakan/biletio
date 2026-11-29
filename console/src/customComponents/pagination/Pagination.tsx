import { Pagination as AntPagination } from 'antd'

interface PaginationProps {
  page: number
  size: number
  totalElements: number
  onChange: (page: number) => void
}

const Pagination = (props: PaginationProps) => {
  const { page, size, totalElements, onChange } = props
  return <AntPagination className="pagination" current={page + 1} pageSize={size} total={totalElements}
    showSizeChanger={false} showTotal={total => total + ' kayıt'} responsive onChange={next => onChange(next - 1)} />
}

export default Pagination
