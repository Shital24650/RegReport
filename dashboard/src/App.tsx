import { useCallback, useEffect, useMemo, useState } from 'react'
import {
  Activity, ArrowDownRight, ArrowUpRight, BarChart3, Bell, CalendarDays,
  CheckCircle2, ChevronDown, CircleAlert, Clock3, FileCheck2, FileClock,
  FilePlus2, Filter, LayoutDashboard, LogOut, Menu, RefreshCw, Search,
  ShieldCheck, WalletCards, X,
} from 'lucide-react'

type Txn = {
  id: number
  transactionReference: string
  accountReference: string
  amount: number
  currency: string
  transactionType: string
  transactionTimestamp: string
  description?: string
  status: 'RECEIVED' | 'ACCEPTED' | 'REJECTED'
}
type Page<T> = { content: T[]; totalElements: number; totalPages: number; number: number }
type Launch = { jobExecutionId: number; status: string; requestId: string; fromDate: string; toDate: string }
type Summary = { reportRunId: number; transactionCount: number; totalAmount: number }
type RecentReport = Launch & { transactionCount?: number; totalAmount?: number }
const txnBase = (import.meta.env.VITE_TXN_API_URL || 'http://localhost:8080').replace(/\/$/, '')
const reportBase = (import.meta.env.VITE_REPORT_API_URL || 'http://localhost:8081').replace(/\/$/, '')
const today = new Date().toISOString().slice(0, 10)
const monthStart = new Date(new Date().getFullYear(), new Date().getMonth(), 1).toISOString().slice(0, 10)
const money = (value: number, currency = 'INR') => new Intl.NumberFormat('en-IN', { style: 'currency', currency, maximumFractionDigits: 2 }).format(value || 0)
const dateTime = (value: string) => new Date(value).toLocaleString('en-IN', { day: '2-digit', month: 'short', hour: '2-digit', minute: '2-digit' })

async function request<T>(url: string, options: RequestInit = {}, token?: string): Promise<T> {
  const headers = new Headers(options.headers)
  if (options.body) headers.set('Content-Type', 'application/json')
  if (token) headers.set('Authorization', `Bearer ${token}`)
  const response = await fetch(url, { ...options, headers })
  if (!response.ok) {
    let message = `Request failed (${response.status})`
    try { const body = await response.json(); message = body.message || body.error || message } catch { /* non-JSON response */ }
    throw new Error(message)
  }
  if (response.status === 204) return undefined as T
  return response.json() as Promise<T>
}

function App() {
  const [token, setToken] = useState('')
  const [role, setRole] = useState('')
  const [username, setUsername] = useState('')
  const [password, setPassword] = useState('')
  const [loginBusy, setLoginBusy] = useState(false)
  const [loginError, setLoginError] = useState('')
  const [transactions, setTransactions] = useState<Txn[]>([])
  const [totalElements, setTotalElements] = useState(0)
  const [page, setPage] = useState(0)
  const [statusFilter, setStatusFilter] = useState('')
  const [searchText, setSearchText] = useState('')
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState('')
  const [lastUpdated, setLastUpdated] = useState<Date | null>(null)
  const [fromDate, setFromDate] = useState(monthStart)
  const [toDate, setToDate] = useState(today)
  const [requestId, setRequestId] = useState(`daily-${today}`)
  const [launching, setLaunching] = useState(false)
  const [reportError, setReportError] = useState('')
  const [recentReports, setRecentReports] = useState<RecentReport[]>([])
  const [activeNav, setActiveNav] = useState('Overview')
  const [mobileMenu, setMobileMenu] = useState(false)

  const loadTransactions = useCallback(async () => {
    if (!token) return
    setLoading(true); setError('')
    try {
      const params = new URLSearchParams({ page: String(page), size: '8', sort: 'transactionTimestamp,desc' })
      if (statusFilter) params.set('status', statusFilter)
      if (searchText.trim()) params.set('accountReference', searchText.trim())
      const data = await request<Page<Txn>>(`${txnBase}/api/transactions?${params}`, {}, token)
      setTransactions(data.content || [])
      setTotalElements(data.totalElements || 0)
      setLastUpdated(new Date())
    } catch (e) { setError(e instanceof Error ? e.message : 'Could not load transactions.') }
    finally { setLoading(false) }
  }, [token, page, statusFilter, searchText])

  useEffect(() => { void loadTransactions() }, [loadTransactions])

  const metrics = useMemo(() => {
    const accepted = transactions.filter(t => t.status === 'ACCEPTED')
    const rejected = transactions.filter(t => t.status === 'REJECTED')
    const received = transactions.filter(t => t.status === 'RECEIVED')
    return {
      accepted: accepted.length,
      rejected: rejected.length,
      received: received.length,
      acceptedAmount: accepted.reduce((sum, t) => sum + Number(t.amount || 0), 0),
      pageCount: transactions.length,
    }
  }, [transactions])

  const handleLogin = async (event: React.FormEvent) => {
    event.preventDefault(); setLoginBusy(true); setLoginError('')
    try {
      const data = await request<{ accessToken: string; role: string }>(`${txnBase}/api/auth/login`, {
        method: 'POST', body: JSON.stringify({ username, password }),
      })
      setToken(data.accessToken); setRole(data.role); setPassword('')
    } catch (e) { setLoginError(e instanceof Error ? e.message : 'Sign-in failed.') }
    finally { setLoginBusy(false) }
  }

  const handleLogout = () => {
    setToken(''); setRole(''); setTransactions([]); setRecentReports([]); setPage(0)
  }

  const launchReport = async (event: React.FormEvent) => {
    event.preventDefault(); setLaunching(true); setReportError('')
    try {
      const launched = await request<Launch>(`${reportBase}/api/reports/transactions`, {
        method: 'POST',
        body: JSON.stringify({ requestId, fromDate, toDate }),
      })
      const next: RecentReport = launched
      try {
        const summary = await request<Summary>(`${reportBase}/api/reports/${launched.jobExecutionId}/summary`)
        next.transactionCount = summary.transactionCount
        next.totalAmount = summary.totalAmount
      } catch { /* launch is valid even if summary retrieval is temporarily unavailable */ }
      setRecentReports(previous => [next, ...previous.filter(r => r.jobExecutionId !== next.jobExecutionId)].slice(0, 5))
      setRequestId(`daily-${today}-${Math.random().toString(36).slice(2, 6)}`)
    } catch (e) { setReportError(e instanceof Error ? e.message : 'Report could not be launched.') }
    finally { setLaunching(false) }
  }

  if (!token) return <main className="login-shell">
    <div className="login-art">
      <div className="brand"><div className="brand-mark"><BarChart3 size={22} /></div><span>Reg<span className="brand-accent">Report</span></span></div>
      <div className="login-message"><div className="eyebrow">BANKING OPERATIONS PLATFORM</div><h1>Clarity across every transaction.</h1><p>One workspace for transaction oversight, regulatory reporting, and operational confidence.</p>
        <div className="login-proof"><span><ShieldCheck size={17}/> Secure access</span><span><Activity size={17}/> Live service data</span></div>
      </div>
      <div className="login-footer">REGREPORT · FINANCIAL OPERATIONS</div>
    </div>
    <div className="login-panel"><form className="login-card" onSubmit={handleLogin}>
      <div className="mobile-brand"><div className="brand-mark"><BarChart3 size={20}/></div><b>Reg<span className="brand-accent">Report</span></b></div>
      <div className="eyebrow">WELCOME BACK</div><h2>Sign in to your workspace</h2><p className="muted">Use your RegReport analyst or administrator credentials.</p>
      <label>Username<input autoComplete="username" value={username} onChange={e=>setUsername(e.target.value)} placeholder="Enter your username" required /></label>
      <label>Password<input type="password" autoComplete="current-password" value={password} onChange={e=>setPassword(e.target.value)} placeholder="Enter your password" required /></label>
      {loginError && <div className="alert error"><CircleAlert size={16}/>{loginError}</div>}
      <button className="primary full" disabled={loginBusy}>{loginBusy ? 'Signing in…' : 'Sign in'} <ArrowUpRight size={17}/></button>
      <div className="login-note"><ShieldCheck size={15}/> Your access token stays in this browser session only.</div>
    </form></div>
  </main>

  return <div className="app-shell">
    <aside className={`sidebar ${mobileMenu ? 'open' : ''}`}>
      <div className="brand"><div className="brand-mark"><BarChart3 size={21}/></div><span>Reg<span className="brand-accent">Report</span></span></div>
      <div className="workspace-label">WORKSPACE</div>
      <nav>
        <button className={activeNav==='Overview'?'nav-item active':'nav-item'} onClick={()=>{setActiveNav('Overview');setMobileMenu(false)}}><LayoutDashboard size={18}/> Overview</button>
        <button className={activeNav==='Transactions'?'nav-item active':'nav-item'} onClick={()=>{setActiveNav('Transactions');setMobileMenu(false)}}><WalletCards size={18}/> Transactions <span className="nav-count">{totalElements}</span></button>
        <button className={activeNav==='Reports'?'nav-item active':'nav-item'} onClick={()=>{setActiveNav('Reports');setMobileMenu(false)}}><FileCheck2 size={18}/> Reports</button>
      </nav>
      <div className="sidebar-bottom">
        <div className="system-card"><div className="system-top"><span className="live-dot"/> Services configured</div><p>Transaction API · Report API</p><small>Connectivity checked on request</small></div>
        <div className="profile"><div className="avatar">{(username || 'U').slice(0,1).toUpperCase()}</div><div className="profile-copy"><b>{username}</b><span>{role || 'Authenticated user'}</span></div><button className="icon-button" aria-label="Sign out" onClick={handleLogout}><LogOut size={17}/></button></div>
      </div>
    </aside>
    {mobileMenu && <button className="scrim" aria-label="Close menu" onClick={()=>setMobileMenu(false)} />}
    <main className="main-area">
      <header className="topbar"><div className="topbar-left"><button className="icon-button mobile-menu-button" onClick={()=>setMobileMenu(true)} aria-label="Open menu"><Menu size={20}/></button><div className="breadcrumb">Workspace <span>/</span> <b>{activeNav}</b></div></div><div className="topbar-right"><span className="secure-tag"><ShieldCheck size={15}/> SECURE SESSION</span><div className="top-avatar">{(username || 'U').slice(0,1).toUpperCase()}</div></div></header>
      <div className="content">
        <section className="page-heading"><div><div className="eyebrow">OPERATIONS OVERVIEW</div><h1>{activeNav === 'Overview' ? 'Good to see you, ' + username : activeNav}</h1><p>Monitor transaction activity and generate regulatory reports.</p></div><button className="outline-button" onClick={()=>void loadTransactions()} disabled={loading}><RefreshCw size={16} className={loading?'spin':''}/> Refresh data</button></section>
        {error && <div className="alert error"><CircleAlert size={16}/>{error}<button className="alert-action" onClick={()=>void loadTransactions()}>Retry</button></div>}
        <div className="data-note"><span className="live-dot"/> Live transaction data from txn-service <span className="note-divider">·</span>{lastUpdated ? `Updated ${lastUpdated.toLocaleTimeString('en-IN')}` : 'Waiting for first response'}</div>
        <section className="metric-grid">
          <article className="metric-card"><div className="metric-head"><span>Total transactions</span><div className="metric-icon blue"><WalletCards size={18}/></div></div><div className="metric-value">{totalElements.toLocaleString('en-IN')}</div><div className="metric-foot"><span className="neutral-dot"/> Matching current filters</div></article>
          <article className="metric-card"><div className="metric-head"><span>Accepted on this page</span><div className="metric-icon green"><CheckCircle2 size={18}/></div></div><div className="metric-value">{metrics.accepted}</div><div className="metric-foot"><span className="positive"><ArrowUpRight size={13}/> ACCEPTED</span> Current page only</div></article>
          <article className="metric-card"><div className="metric-head"><span>Rejected on this page</span><div className="metric-icon red"><CircleAlert size={18}/></div></div><div className="metric-value">{metrics.rejected}</div><div className="metric-foot"><span className="negative"><ArrowDownRight size={13}/> REJECTED</span> Current page only</div></article>
          <article className="metric-card"><div className="metric-head"><span>Accepted value · page</span><div className="metric-icon violet"><BarChart3 size={18}/></div></div><div className="metric-value compact">{money(metrics.acceptedAmount)}</div><div className="metric-foot"><span className="neutral-dot"/> Sum of accepted rows on this page</div></article>
        </section>
        <section className="primary-grid">
          <article className="panel transactions-panel">
            <div className="panel-heading"><div><h2>Recent transactions</h2><p>Latest records returned by the transaction API</p></div><button className="text-button" onClick={()=>setActiveNav('Transactions')}>View all <ArrowUpRight size={15}/></button></div>
            <div className="table-tools"><div className="search-box"><Search size={16}/><input value={searchText} onChange={e=>{setPage(0);setSearchText(e.target.value)}} placeholder="Search account reference"/></div><div className="filter-select"><Filter size={15}/><select value={statusFilter} onChange={e=>{setPage(0);setStatusFilter(e.target.value)}}><option value="">All statuses</option><option value="ACCEPTED">Accepted</option><option value="REJECTED">Rejected</option><option value="RECEIVED">Received</option></select><ChevronDown size={14}/></div></div>
            <div className="table-wrap"><table><thead><tr><th>REFERENCE</th><th>ACCOUNT</th><th>TYPE</th><th>DATE</th><th>AMOUNT</th><th>STATUS</th></tr></thead><tbody>
              {loading && <tr><td colSpan={6} className="empty-state">Loading transaction records…</td></tr>}
              {!loading && transactions.length===0 && <tr><td colSpan={6} className="empty-state">No transactions match the current filters.</td></tr>}
              {!loading && transactions.map(tx=><tr key={tx.id}><td><b className="reference">{tx.transactionReference}</b><small>#{tx.id}</small></td><td>{tx.accountReference}</td><td>{tx.transactionType}</td><td>{dateTime(tx.transactionTimestamp)}</td><td className="amount">{money(Number(tx.amount),tx.currency || 'INR')}</td><td><span className={`status ${tx.status.toLowerCase()}`}><i/>{tx.status}</span></td></tr>)}
            </tbody></table></div>
            <div className="table-pagination"><span>Showing {transactions.length ? page*8+1 : 0}–{page*8+transactions.length} of {totalElements}</span><div><button disabled={page===0 || loading} onClick={()=>setPage(p=>p-1)}>Previous</button><button disabled={(page+1)*8>=totalElements || loading} onClick={()=>setPage(p=>p+1)}>Next</button></div></div>
          </article>
          <article className="panel report-panel">
            <div className="panel-heading"><div><h2>Generate a report</h2><p>Run the Spring Batch reporting pipeline</p></div><div className="panel-icon"><FilePlus2 size={19}/></div></div>
            <form className="report-form" onSubmit={launchReport}>
              <label>Request ID<input value={requestId} onChange={e=>setRequestId(e.target.value)} pattern="[A-Za-z0-9._-]{1,80}" maxLength={80} required/><small>Use a unique ID for each new completed report.</small></label>
              <div className="date-fields"><label>From date<input type="date" value={fromDate} max={toDate} onChange={e=>setFromDate(e.target.value)} required/></label><label>To date<input type="date" value={toDate} min={fromDate} onChange={e=>setToDate(e.target.value)} required/></label></div>
              {reportError && <div className="alert error"><CircleAlert size={15}/>{reportError}</div>}
              <button className="primary full" disabled={launching}>{launching?'Launching report…':'Generate regulatory report'} <ArrowUpRight size={16}/></button>
            </form>
            <div className="report-hint"><Clock3 size={16}/><span>Reports run asynchronously through Spring Batch. A successful launch returns an execution ID.</span></div>
          </article>
        </section>
        <section className="panel report-history">
          <div className="panel-heading"><div><h2>Reports launched this session</h2><p>Execution results returned by report-service during this browser session</p></div><span className="history-count">{recentReports.length} RUNS</span></div>
          {recentReports.length===0 ? <div className="history-empty"><div className="empty-icon"><FileClock size={22}/></div><div><b>No reports launched yet</b><p>Your report executions will appear here after the first successful launch.</p></div></div> :
            <div className="history-list">{recentReports.map(r=><div className="history-row" key={r.jobExecutionId}><div className="history-icon"><FileCheck2 size={18}/></div><div className="history-main"><b>{r.requestId}</b><span>{r.fromDate} → {r.toDate} · Execution #{r.jobExecutionId}</span></div><span className={`status ${r.status.toLowerCase()==='completed'?'accepted':'received'}`}><i/>{r.status}</span><div className="history-amount">{r.transactionCount !== undefined ? `${r.transactionCount} records · ${money(Number(r.totalAmount))}` : 'Summary unavailable'}</div></div>)}</div>}
        </section>
        <footer className="footer"><span>© {new Date().getFullYear()} RegReport · Banking operations workspace</span><span><ShieldCheck size={14}/> Session protected · API access controlled by service roles</span></footer>
      </div>
    </main>
  </div>
}

export default App
