import CabecalhoPagina from '../components/CabecalhoPagina'

interface BlocoTexto {
  titulo: string
  paragrafos: string[]
}

// textos dos termos de uso e da política de privacidade
const BLOCOS: BlocoTexto[] = [
  {
    titulo: 'Sobre o Zyra',
    paragrafos: [
      'O Zyra é um programa de missões sustentáveis ligado ao transporte público, desenvolvido como projeto acadêmico. Você realiza missões, acumula pontos e pode convertê-los em saldo de transporte.',
      'A conversão de pontos em saldo de transporte é simulada: nenhum dinheiro real circula pelo Zyra.',
    ],
  },
  {
    titulo: 'Termos de uso',
    paragrafos: [
      'A conta é pessoal: crie apenas uma conta e não compartilhe sua senha.',
      'É proibido usar programas automáticos, informar dados falsos ou tentar ganhar pontos sem realizar as missões. Em caso de fraude, a equipe pode bloquear a conta.',
      'Os pontos não têm valor em dinheiro e podem ser cancelados se forem obtidos de forma irregular.',
    ],
  },
  {
    titulo: 'Quais dados coletamos',
    paragrafos: [
      'Na criação da conta: nome, e-mail, senha e a data em que você aceitou estes termos. A senha é guardada de forma criptografada: nem a equipe do Zyra consegue vê-la.',
      'Se você entrar com o Google: recebemos do Google apenas o seu nome, o seu e-mail e um código que identifica a sua conta Google. Nesse caso, a conta não tem senha no Zyra, e o Google não recebe nenhum dado das suas missões ou dos seus pontos.',
      'No formulário de contato: nome, e-mail, telefone (opcional) e a mensagem enviada.',
      'Para impedir robôs, o formulário de contato e a criação de conta com senha usam o Google reCAPTCHA (a caixa "Não sou um robô"). Ele recebe do seu navegador as informações de que precisa para essa verificação e segue a Política de Privacidade e os Termos de Serviço do Google. Os dados que você digita no formulário não são enviados ao Google.',
    ],
  },
  {
    titulo: 'Para que usamos seus dados',
    paragrafos: [
      'Para identificar sua conta, permitir o login e registrar suas missões e seus pontos. Os dados do formulário de contato servem apenas para responder à sua mensagem.',
      'Não vendemos nem compartilhamos seus dados com outras empresas.',
    ],
  },
  {
    titulo: 'Sua sessão',
    paragrafos: [
      'Ao entrar, o navegador guarda uma chave de acesso que vale por 60 minutos e é apagada quando você fecha a aba. Não usamos cookies de rastreamento.',
    ],
  },
  {
    titulo: 'Como excluir sua conta',
    paragrafos: [
      'Na sua área, em "Meu perfil", use a opção "Excluir minha conta". Seus dados pessoais são apagados (substituídos por dados anônimos) e seus pontos são perdidos. O histórico de pontos continua existindo sem identificar você, para controle do programa.',
      'Dúvidas sobre seus dados podem ser enviadas pela página de contato.',
    ],
  },
]

// termos de uso e política de privacidade (link no cadastro); página com uma seção só
function PaginaPrivacidade() {
  return (
    <section
      aria-label="Termos de uso e política de privacidade"
      className="mx-auto max-w-[1300px] p-[3.2rem_1.6rem_5.2rem] mobile-lg:p-[4.8rem_2.4rem_6.4rem] tablet:p-[5.6rem_4rem_7.2rem] desktop:p-[6.4rem_6.4rem_8rem]"
    >
      <CabecalhoPagina
        titulo="Termos de uso e privacidade:"
        descricao="O que você precisa saber antes de criar sua conta no Zyra."
      />

      <div className="mx-auto flex max-w-[76rem] flex-col gap-[3.2rem]">
        {BLOCOS.map((bloco) => (
          <article key={bloco.titulo} className="flex flex-col gap-[1.2rem]">
            <h2 className="font-texto text-[1.9rem] font-bold text-title">{bloco.titulo}</h2>
            {bloco.paragrafos.map((paragrafo) => (
              <p key={paragrafo} className="font-texto text-[1.5rem] leading-[1.7] text-text-dark">
                {paragrafo}
              </p>
            ))}
          </article>
        ))}
      </div>
    </section>
  )
}

export default PaginaPrivacidade
