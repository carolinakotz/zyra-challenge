import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import { createBrowserRouter, Navigate, RouterProvider } from 'react-router'
import './index.css'
import App from './App.tsx'
import PaginaInicio from './pages/PaginaInicio'
import PaginaSobre from './pages/PaginaSobre'
import PaginaMissoes from './pages/PaginaMissoes'
import PaginaIntegrantes from './pages/PaginaIntegrantes'
import PaginaFaq from './pages/PaginaFaq'
import PaginaContato from './pages/PaginaContato'
import PaginaCadastroMissao from './pages/PaginaCadastroMissao'
import PaginaDetalheMissao from './pages/PaginaDetalheMissao'
import PaginaEdicaoMissao from './pages/PaginaEdicaoMissao'
import PaginaErro from './pages/PaginaErro'
import PaginaEntrar from './pages/PaginaEntrar'
import PaginaCriarConta from './pages/PaginaCriarConta'
import PaginaPrivacidade from './pages/PaginaPrivacidade'
import PaginaAdmin from './pages/PaginaAdmin'
import PaginaMissoesAdmin from './pages/PaginaMissoesAdmin'
import PaginaRealizacoesAdmin from './pages/PaginaRealizacoesAdmin'
import PaginaResgatesAdmin from './pages/PaginaResgatesAdmin'
import PaginaUsuariosAdmin from './pages/PaginaUsuariosAdmin'
import PaginaDetalheUsuarioAdmin from './pages/PaginaDetalheUsuarioAdmin'
import PaginaConta from './pages/PaginaConta'
import PaginaPerfil from './pages/PaginaPerfil'
import PaginaMinhasMissoes from './pages/PaginaMinhasMissoes'
import PaginaExtrato from './pages/PaginaExtrato'
import PaginaResgates from './pages/PaginaResgates'
import PaginaContatosAdmin from './pages/PaginaContatosAdmin'
import RotaAdmin from './components/RotaAdmin'
import RotaUsuario from './components/RotaUsuario'

// App é o layout (cabeçalho + rodapé); as rotas filhas aparecem no <Outlet /> dele
const router = createBrowserRouter([
  {
    path: '/',
    element: <App />,
    // mostrado no lugar de App quando a rota não existe ou uma página lança erro
    errorElement: <PaginaErro />,
    children: [
      // cada página controla a própria largura e os próprios espaçamentos
      { index: true, element: <PaginaInicio /> },
      { path: 'sobre', element: <PaginaSobre /> },
      { path: 'missoes', element: <PaginaMissoes /> },
      { path: 'integrantes', element: <PaginaIntegrantes /> },
      { path: 'faq', element: <PaginaFaq /> },
      { path: 'contato', element: <PaginaContato /> },
      // login de usuários e admins
      { path: 'entrar', element: <PaginaEntrar /> },
      // endereço antigo do login: continua funcionando para não quebrar links
      { path: 'login', element: <Navigate to="/entrar" replace /> },
      { path: 'criar-conta', element: <PaginaCriarConta /> },
      { path: 'privacidade', element: <PaginaPrivacidade /> },
      { path: 'missoes/:id', element: <PaginaDetalheMissao /> },
      // endereço antigo do cadastro de missão: continua funcionando para não quebrar links
      // ("nova" é texto fixo, então tem prioridade sobre "missoes/:id")
      { path: 'missoes/nova', element: <Navigate to="/admin/missoes/nova" replace /> },
      // só para admin (painel, missões, realizações, usuários, resgates, mensagens de contato):
      // sem sessão, o RotaAdmin manda para o /entrar; usuário vai para /conta
      {
        element: <RotaAdmin />,
        children: [
          { path: 'admin', element: <PaginaAdmin /> },
          { path: 'admin/missoes', element: <PaginaMissoesAdmin /> },
          { path: 'admin/missoes/nova', element: <PaginaCadastroMissao /> },
          { path: 'admin/missoes/:id/editar', element: <PaginaEdicaoMissao /> },
          { path: 'admin/realizacoes', element: <PaginaRealizacoesAdmin /> },
          { path: 'admin/usuarios', element: <PaginaUsuariosAdmin /> },
          { path: 'admin/usuarios/:id', element: <PaginaDetalheUsuarioAdmin /> },
          { path: 'admin/resgates', element: <PaginaResgatesAdmin /> },
          { path: 'admin/contatos', element: <PaginaContatosAdmin /> },
        ],
      },
      // só para usuário logado: sem sessão, o RotaUsuario manda para o /entrar; admin vai para /admin
      {
        element: <RotaUsuario />,
        children: [
          { path: 'conta', element: <PaginaConta /> },
          { path: 'conta/perfil', element: <PaginaPerfil /> },
          { path: 'conta/missoes', element: <PaginaMinhasMissoes /> },
          { path: 'conta/extrato', element: <PaginaExtrato /> },
          { path: 'conta/resgates', element: <PaginaResgates /> },
        ],
      },
    ],
  },
])

createRoot(document.getElementById('root')!).render(
  <StrictMode>
    <RouterProvider router={router} />
  </StrictMode>,
)
