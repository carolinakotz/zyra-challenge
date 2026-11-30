import { useLocation } from 'react-router'
import HeroInicio from '../components/HeroInicio'
import MensagemRetorno from '../components/MensagemRetorno'
import SecaoDestaques from '../components/SecaoDestaques'
import Separador from '../components/Separador'
import { ehAvisoNavegacao } from '../types/navegacao'

// cada seção controla a própria largura e os próprios espaçamentos, como no projeto original
// aviso vindo de outra página (ex.: "Sua conta foi excluída.") aparece no topo
function PaginaInicio() {
  const location = useLocation()
  const aviso = ehAvisoNavegacao(location.state) ? location.state : null

  return (
    <>
      {aviso && (
        <div className="mx-auto max-w-[1300px] px-[1.6rem] pt-[2.4rem] tablet:px-[3.2rem]">
          <MensagemRetorno tipo={aviso.tipo} texto={aviso.mensagem} />
        </div>
      )}
      <HeroInicio />
      <Separador />
      <SecaoDestaques />
    </>
  )
}

export default PaginaInicio
