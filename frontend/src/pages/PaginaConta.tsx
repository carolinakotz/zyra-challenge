import CabecalhoPagina from '../components/CabecalhoPagina'

// área do usuário logado (/conta)
// versão inicial: só as boas-vindas; perfil, missões e pontos entram nas próximas versões
function PaginaConta() {
  return (
    <section
      aria-label="Minha conta"
      className="mx-auto max-w-[1300px] p-[3.2rem_1.6rem_5.2rem] mobile-lg:p-[4.8rem_2.4rem_6.4rem] tablet:p-[5.6rem_4rem_7.2rem] desktop:p-[6.4rem_6.4rem_8rem]"
    >
      <CabecalhoPagina
        titulo="Minha conta:"
        descricao="Olá! Esta é a sua área no Zyra. Em breve você vai acompanhar aqui suas missões, seus pontos e seu perfil."
      />
    </section>
  )
}

export default PaginaConta
