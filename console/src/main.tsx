import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import { App as AntdApp, ConfigProvider } from 'antd'
import trTR from 'antd/locale/tr_TR'
import dayjs from 'dayjs'
import 'dayjs/locale/tr'
import 'antd/dist/reset.css'
import App from './App'

dayjs.locale('tr')
const root = document.getElementById('root')
if (!root) throw new Error('Uygulamanın kök elemanı bulunamadı.')

createRoot(root).render(
  <StrictMode>
    <ConfigProvider locale={trTR} theme={{
      token: { colorPrimary: '#236a53', colorInfo: '#236a53', borderRadius: 8, controlHeight: 40,
        fontFamily: "'Avenir Next', 'Segoe UI', system-ui, sans-serif", colorBgLayout: '#f6f7f4' },
      components: { Layout: { headerBg: '#ffffff', siderBg: '#ffffff' }, Menu: { itemSelectedBg: '#eaf0df' } },
    }}>
      <AntdApp><App /></AntdApp>
    </ConfigProvider>
  </StrictMode>,
)
