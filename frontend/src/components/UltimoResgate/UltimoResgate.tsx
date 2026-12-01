import { Link } from 'react-router'
import { useFetch } from '../../hooks/useFetch'
import { listarMeusResgates } from '../../services/resgateService'
import { formatarCentavos } from '../../utils/formatarCentavos'
import { formatarDataHora } from '../../utils/formatarDataHora'
import { CLASSE_STATUS_RESGATE, ROTULO_STATUS_RESGATE } from '../../utils/rotulosResgate'

// busca só o resgate mais recente (primeira página com 1 item); definida fora do componente para ser estável
const buscarUltimo = (sinal: AbortSignal) => listarMeusResgates(0, 1, sinal)

// bloco "Último resgate" do painel (/conta)
// enquanto carrega ou se a busca falhar, não mostra nada: o painel continua funcionando sem ele
function UltimoResgate() {
  const { dados } = useFetch(buscarUltimo)
  if (dados === null) return null

  const ultimo = dados[0]

  return (
    <div className="mx-auto mb-[3.2rem] flex max-w-[76rem] flex-col gap-[0.8rem] rounded-xl bg-card-light-green p-[2rem] shadow-cartao tablet:p-[2.4rem]">
      <h2 className="font-texto text-[1.7rem] font-bold text-title">Último resgate</h2>
      {ultimo ? (
        <>
          <p className="flex flex-wrap items-center gap-[0.8rem] font-texto text-[1.5rem] text-text-dark">
            <span className="font-bold text-hover">{formatarCentavos(ultimo.valorCentavos)}</span>
            <span>· {ultimo.pontosTotal} pts ·</span>
            <time dateTime={ultimo.dataResgate}>{formatarDataHora(ultimo.dataResgate)}</time>
            <span
              className={`rounded-full px-[1.2rem] py-[0.2rem] text-[1.3rem] font-semibold ${CLASSE_STATUS_RESGATE[ultimo.status]}`}
            >
              {ROTULO_STATUS_RESGATE[ultimo.status]}
            </span>
          </p>
          <p className="font-texto text-[1.4rem] text-text-dark">
            Código: <span className="font-semibold tracking-[0.05em] text-title">{ultimo.codigoRecarga}</span>
          </p>
        </>
      ) : (
        <p className="font-texto text-[1.4rem] text-text-dark">
          Você ainda não fez nenhum resgate.{' '}
          <Link to="/conta/resgates" className="font-semibold text-hover underline">
            Converter pontos em saldo
          </Link>
        </p>
      )}
    </div>
  )
}

export default UltimoResgate
