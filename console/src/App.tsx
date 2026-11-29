import { useEffect, useState, useSyncExternalStore } from 'react'
import type { ReactNode } from 'react'
import { Alert, Avatar, Button, Flex, Layout, Menu, Result, Space, Tag, Typography } from 'antd'
import type { MenuProps } from 'antd'
import { CalendarOutlined, LogoutOutlined, TeamOutlined, IdcardOutlined } from '@ant-design/icons'
import Login from './pages/login'
import Register from './pages/register'
import Events from './pages/events'
import EventDetails from './pages/eventDetails'
import MyTickets from './pages/myTickets'
import TicketDetails from './pages/ticketDetails'
import EventAdministration from './pages/eventAdministration'
import UserAdministration from './pages/userAdministration'
import TicketAdministration from './pages/ticketAdministration'
import { closeSession, getSession, subscribeSession } from './utils/session'
import { errorMessage, navigate } from './utils/format'
import { logout } from './pages/login/Service'
import './App.css'

const App = () => {
  const session = useSyncExternalStore(subscribeSession, getSession)
  const [path, setPath] = useState(() => window.location.hash.slice(1) || '/events')
  const [loggingOut, setLoggingOut] = useState(false)
  const [logoutError, setLogoutError] = useState('')

  useEffect(() => {
    const updatePath = () => setPath(window.location.hash.slice(1) || '/events')
    window.addEventListener('hashchange', updatePath)
    return () => window.removeEventListener('hashchange', updatePath)
  }, [])
  useEffect(() => {
    setLogoutError('')
    if (!session) return
    const timeout = window.setTimeout(() => closeSession('Oturum süren doldu. Yeniden giriş yap.'), Math.max(0, session.expiresAt - Date.now()))
    return () => window.clearTimeout(timeout)
  }, [session])

  const handleLogout = async () => {
    if (loggingOut) return
    setLoggingOut(true)
    setLogoutError('')
    try { await logout(); closeSession(); navigate('/login') }
    catch (reason) { setLogoutError(errorMessage(reason)) }
    finally { setLoggingOut(false) }
  }

  if (!session) return <main className="auth-layout">
    <section className="auth-intro">
      <a className="wordmark" href="#/login">biletio<span>↗</span></a>
      <div><span className="intro-label">KAMPÜS HAYATI, BİR BİLET UZAĞINDA.</span><h2>Bir araya<br />gelmek güzel.</h2><p>Konserlerden atölyelere, kampüsteki deneyimlere yerini ayır.</p>
        <div className="intro-ticket" aria-hidden="true"><span>BİR SONRAKİ GÜZEL ANIN</span><strong>Burada başlıyor.</strong><span>KEŞFET · KATIL · BULUŞ</span></div>
      </div><small>© {new Date().getFullYear()} Biletio</small>
    </section><div className="auth-form-area">{path === '/register' ? <Register /> : <Login />}</div>
  </main>

  const isAdmin = session.role === 'ADMIN'
  const eventMatch = /^\/events\/(\d+)$/.exec(path)
  const ticketMatch = /^\/tickets\/(\d+)$/.exec(path)
  const validId = (value: string) => Number.isSafeInteger(Number(value)) && Number(value) > 0
  let page: ReactNode
  if (path === '/events' || path === '/login' || path === '/register' || path === '/') page = <Events />
  else if (eventMatch && validId(eventMatch[1])) page = <EventDetails key={path} eventId={Number(eventMatch[1])} />
  else if (path === '/tickets') page = <MyTickets />
  else if (ticketMatch && validId(ticketMatch[1])) page = <TicketDetails key={path} ticketId={Number(ticketMatch[1])} />
  else if (isAdmin && path === '/administration/events') page = <EventAdministration />
  else if (isAdmin && path === '/administration/users') page = <UserAdministration />
  else if (isAdmin && path === '/administration/tickets') page = <TicketAdministration />
  else page = <Result status="403" title="Bu sayfaya ulaşılamıyor." subTitle="Adres geçersiz veya bu sayfa için yetkin bulunmuyor."
    extra={<Button type="primary" href="#/events">Etkinliklere dön</Button>} />

  const menuItems: MenuProps['items'] = [
    { key: '/events', icon: <CalendarOutlined />, label: 'Etkinlikler' },
    { key: '/tickets', icon: <IdcardOutlined />, label: 'Biletlerim' },
    ...(isAdmin ? [{ type: 'group' as const, label: 'YÖNETİM', children: [
      { key: '/administration/events', icon: <CalendarOutlined />, label: 'Etkinlik yönetimi' },
      { key: '/administration/tickets', icon: <IdcardOutlined />, label: 'Bilet yönetimi' },
      { key: '/administration/users', icon: <TeamOutlined />, label: 'Kullanıcılar' },
    ] }] : []),
  ]
  const selectedMenu = path.startsWith('/administration/') ? path : path.startsWith('/tickets') ? '/tickets' : '/events'

  return <Layout className="app-shell">
    <Layout.Sider width={230} breakpoint="lg" collapsedWidth={0} className="sidebar" theme="light">
      <a className="wordmark" href="#/events">biletio<span>↗</span></a>
      <Menu mode="inline" items={menuItems} selectedKeys={[selectedMenu]} onClick={({ key }) => navigate(key)} />
    </Layout.Sider>
    <Layout>
      <Layout.Header className="topbar"><Flex align="center" justify="space-between" gap="middle" wrap>
        <Typography.Text className="topbar-title">DENEYİMLER BİRİKTİR.</Typography.Text>
        <Space wrap><Avatar>{session.email.slice(0, 1).toUpperCase()}</Avatar><Typography.Text className="account-email">{session.email}</Typography.Text>
          <Tag>{isAdmin ? 'Yönetici' : 'Öğrenci'}</Tag><Button icon={<LogoutOutlined />} onClick={handleLogout} loading={loggingOut}>Çıkış yap</Button></Space>
      </Flex></Layout.Header>
      <Layout.Content className="main-content" key={session.userId}>{logoutError && <Alert className="page-alert" type="error" showIcon title={logoutError} />}{page}</Layout.Content>
      <Layout.Footer className="workspace-footer">Biletio · Kampüsün buluşma noktası</Layout.Footer>
    </Layout>
  </Layout>
}

export default App
