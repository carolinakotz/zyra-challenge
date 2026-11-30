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
import PaginaConta from './pages/PaginaConta'
import PaginaPerfil from './pages/PaginaPerfil'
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
      // só para admin (painel, cadastro e edição de missão, mensagens de contato):
      // sem sessão, o RotaAdmin manda para o /entrar; usuário vai para /conta
      // ("nova" é texto fixo, então continua com prioridade sobre ":id")
      {
        element: <RotaAdmin />,
        children: [
          { path: 'admin', element: <PaginaAdmin /> },
          { path: 'missoes/nova', element: <PaginaCadastroMissao /> },
          { path: 'missoes/:id/editar', element: <PaginaEdicaoMissao /> },
          { path: 'admin/contatos', element: <PaginaContatosAdmin /> },
        ],
      },
      // só para usuário logado: sem sessão, o RotaUsuario manda para o /entrar; admin vai para /admin
      {
        element: <RotaUsuario />,
        children: [
          { path: 'conta', element: <PaginaConta /> },
          { path: 'conta/perfil', element: <PaginaPerfil /> },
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
