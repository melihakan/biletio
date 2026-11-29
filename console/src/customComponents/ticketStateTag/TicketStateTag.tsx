import { Tag } from 'antd'
import type { TicketState } from '../../models/ticket'
import { ticketStateLabels } from '../../models/ticket'

const colors: Record<TicketState, string> = {
  PENDING_RESERVATION: 'processing', PENDING_PAYMENT: 'processing', RELEASING_CAPACITY: 'warning',
  CONFIRMED: 'success', FAILED: 'error',
}

interface TicketStateTagProps {
  state: TicketState
}

const TicketStateTag = (props: TicketStateTagProps) => {
  const { state } = props
  return <Tag color={colors[state]}>{ticketStateLabels[state]}</Tag>
}

export default TicketStateTag
