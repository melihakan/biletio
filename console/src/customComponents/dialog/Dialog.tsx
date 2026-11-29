import { Modal } from 'antd'
import type { ReactNode } from 'react'

interface DialogProps { title: string; children: ReactNode; onClose: () => void }

const Dialog = (props: DialogProps) => {
  const { title, children, onClose } = props
  return <Modal open centered title={title} onCancel={onClose} footer={null} destroyOnHidden>{children}</Modal>
}

export default Dialog
