import { useState } from 'react'
import { useForm } from 'react-hook-form'
import { useNavigate } from 'react-router'
import { useSessao } from '../../hooks/useSessao'
import { ErroApi } from '../../services/api'
import { excluirConta } from '../../services/contaService'
import type { ExclusaoContaEntradaDTO } from '../../types/conta'
import type { AvisoNavegacao } from '../../types/navegacao'
import BlocoPerfil from '../BlocoPerfil'
import BotaoGoogle from '../BotaoGoogle'
import CampoTexto from '../CampoTexto'
import MensagemRetorno from '../MensagemRetorno'

// botão vermelho, só para a ação que não tem volta
const CLASSE_BOTAO_PERIGO =
  'block w-full rounded-controle bg-erro px-[2.4rem] py-[1.3rem] text-center font-texto text-[1.5rem] font-semibold text-white transition-[transform,opacity] duration-300 hover:scale-[1.02] active:scale-[0.99] disabled:cursor-not-allowed disabled:opacity-70 mobile-lg:text-[1.6rem]'
const CLASSE_BOTAO_CANCELAR =
  'block w-full rounded-controle border-[1.5px] border-separator-dark px-[2.4rem] py-[1.3rem] text-center font-texto text-[1.5rem] font-semibold text-title transition-transform duration-300 hover:scale-[1.02] disabled:cursor-not-allowed disabled:opacity-70 mobile-lg:text-[1.6rem]'

interface BlocoExclusaoContaProps {
  // false nas contas criadas pelo Google: a confirmação é feita pelo botão do Google, no lugar da senha
  possuiSenha: boolean
}

// bloco "Excluir minha conta": avisa o que acontece e pede a senha (ou a conta Google) para confirmar
// a confirmação só aparece depois do primeiro clique, para ninguém excluir sem querer
function BlocoExclusaoConta({ possuiSenha }: BlocoExclusaoContaProps) {
  const { sair } = useSessao()
  const navigate = useNavigate()
  const [confirmando, setConfirmando] = useState(false)
  const [erroApi, setErroApi] = useState<string | null>(null)
  // confirmação pelo Google em andamento (a conta sem senha não usa o formulário)
  const [excluindoGoogle, setExcluindoGoogle] = useState(false)

  const {
    register,
    handleSubmit,
    reset,
    formState: { errors, isSubmitting },
  } = useForm<ExclusaoContaEntradaDTO>({ defaultValues: { senha: '' } })

  function cancelar() {
    setConfirmando(false)
    setErroApi(null)
    reset({ senha: '' })
  }

  // conta com senha: { senha }; conta criada pelo Google: { credencialGoogle }
  async function enviar(valores: ExclusaoContaEntradaDTO) {
    setErroApi(null)
    try {
      await excluirConta(valores)
      // navega antes de limpar a sessão: assim o RotaUsuario não chega a mandar para o /entrar
      const aviso: AvisoNavegacao = { mensagem: 'Sua conta foi excluída.', tipo: 'sucesso' }
      navigate('/', { replace: true, state: aviso })
      sair()
    } catch (e) {
      setErroApi(e instanceof ErroApi ? e.message : 'Não foi possível excluir a conta. Tente novamente.')
    }
  }

  // o Google devolveu um token novo da conta da pessoa: o backend confere se é a mesma conta Google
  async function confirmarComGoogle(credencialGoogle: string) {
    setExcluindoGoogle(true)
    await enviar({ credencialGoogle })
    setExcluindoGoogle(false)
  }

  return (
    <BlocoPerfil titulo="Excluir minha conta">
      <div className="flex flex-col gap-[0.8rem] font-texto text-[1.5rem] leading-[1.7] text-text-dark">
        <p>Esta ação não pode ser desfeita. Ao excluir a conta:</p>
        <ul className="list-disc pl-[2.4rem]">
          <li>seus dados pessoais (nome e e-mail) são apagados;</li>
          <li>seus pontos são perdidos;</li>
          <li>você sai da conta neste navegador.</li>
        </ul>
      </div>

      {!confirmando && (
        <button type="button" onClick={() => setConfirmando(true)} className={CLASSE_BOTAO_PERIGO}>
          Excluir minha conta
        </button>
      )}

      {confirmando && !possuiSenha && (
        <>
          {erroApi && <MensagemRetorno tipo="erro" texto={erroApi} />}

          <p className="font-texto text-[1.5rem] leading-[1.7] text-text-dark">
            Sua conta entra pelo Google. Para confirmar a exclusão, escolha de novo a sua conta Google no botão abaixo.
          </p>
          <div inert={excluindoGoogle} className={excluindoGoogle ? 'opacity-50' : undefined}>
            <BotaoGoogle texto="continue_with" aoReceberCredencial={confirmarComGoogle} />
          </div>
          {excluindoGoogle && (
            <p role="status" className="text-center font-texto text-[1.4rem] text-text-dark">
              Excluindo...
            </p>
          )}
          <button type="button" onClick={cancelar} disabled={excluindoGoogle} className={CLASSE_BOTAO_CANCELAR}>
            Cancelar
          </button>
        </>
      )}

      {confirmando && possuiSenha && (
        <>
          {erroApi && <MensagemRetorno tipo="erro" texto={erroApi} />}

          <form noValidate onSubmit={handleSubmit(enviar)} className="flex flex-col gap-[2rem]">
            <CampoTexto
              id="exclusao-senha"
              label="Digite sua senha para confirmar"
              type="password"
              autoComplete="current-password"
              register={register('senha', { required: 'Informe a sua senha para confirmar.' })}
              erro={errors.senha?.message}
            />

            <div className="flex flex-col gap-[1.2rem] tablet:flex-row">
              <button type="button" onClick={cancelar} disabled={isSubmitting} className={CLASSE_BOTAO_CANCELAR}>
                Cancelar
              </button>
              <button type="submit" disabled={isSubmitting} className={CLASSE_BOTAO_PERIGO}>
                {isSubmitting ? 'Excluindo...' : 'Confirmar exclusão'}
              </button>
            </div>
          </form>
        </>
      )}
    </BlocoPerfil>
  )
}

export default BlocoExclusaoConta
