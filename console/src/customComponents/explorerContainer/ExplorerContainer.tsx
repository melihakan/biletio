import { Alert, Button, Card, Flex, Skeleton, Typography } from 'antd'
import { ReloadOutlined } from '@ant-design/icons'
import type { ReactNode } from 'react'

interface ExplorerContainerProps {
  title: string
  description: string
  filterComponent?: ReactNode
  listComponentTitle?: ReactNode
  listComponent: ReactNode
  paginationComponent?: ReactNode
  loading?: boolean
  error?: string
  onRetry?: () => void
}

const ExplorerContainer = (props: ExplorerContainerProps) => {
  return <section className="explorer">
    <Flex className="page-heading" justify="space-between" align="center" gap="middle" wrap>
      <div><Typography.Text className="eyebrow">BİLETİO / KAMPÜS</Typography.Text>
        <Typography.Title level={1}>{props.title}</Typography.Title>
        <Typography.Paragraph type="secondary">{props.description}</Typography.Paragraph>
      </div>{props.listComponentTitle}
    </Flex>
    {props.filterComponent && <Card className="filter-panel" size="small">{props.filterComponent}</Card>}
    {props.error && <Alert className="page-alert" type="error" showIcon title={props.error}
      action={props.onRetry && <Button icon={<ReloadOutlined />} onClick={props.onRetry}>Tekrar dene</Button>} />}
    <div aria-busy={props.loading}>
      {props.loading ? <Card><Skeleton active paragraph={{ rows: 6 }} /></Card> : !props.error && props.listComponent}
    </div>
    {!props.loading && !props.error && props.paginationComponent}
  </section>
}

export default ExplorerContainer
