import { Component, inject } from '@angular/core';
import { NavigationEnd, Router } from '@angular/router';
import { filter } from 'rxjs/operators';
import { RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { MatIconModule } from '@angular/material/icon';
import { FormsModule } from '@angular/forms';
import { ApiService, EmergencyAlertStatus } from './core/api.service';
import { AuthStorage } from './core/auth-storage';

@Component({
  selector:'app-root',
  standalone:true,
  imports:[RouterOutlet,RouterLink,RouterLinkActive,MatIconModule,FormsModule],
  templateUrl:'./app.html',
  styleUrl:'./app.scss'
})
export class App {
  private api = inject(ApiService);
  private authStorage = inject(AuthStorage);
  searchText = '';
  searchResults: {type:string,title:string,route:string}[] = [];
  darkMode = false;
  mobileMenuOpen = false;
  sidebarCollapsed = false;
  isLoginPage = false;
  showBackButton = false;
  dailyPhrase = '';
  userName = 'Usuário';
  sosDialogOpen = false;
  sosSending = false;
  sosHistoryLoading = false;
  sosError = '';
  sosOutcome = '';
  sosAccepted: boolean | null = null;
  sosHistory: EmergencyAlertStatus[] = [];

  get userInitial(): string {
    return (this.userName.trim().charAt(0) || 'U').toUpperCase();
  }
  private readonly dailyPhrases = [
    'Grandes sonhos começam com pequenos passos.',
    'Um passo de cada vez também é progresso.',
    'Você não precisa fazer tudo hoje.',
    'Organizar o dia é abrir espaço para o que importa.',
    'Feito é melhor que perfeito.',
    'Pequenos avanços constroem grandes mudanças.',
    'Seu ritmo também conta.',
    'Hoje é um bom dia para recomeçar.',
    'Respire, escolha uma coisa e comece.',
    'Cuidar de você também faz parte da agenda.'
  ];

  private router = inject(Router);

  constructor() {
    this.isLoginPage = this.isAuthPage();
    this.updateBackButton();
    this.dailyPhrase = this.getDailyPhrase();
    this.loadUserName();
    this.router.events.pipe(filter(event => event instanceof NavigationEnd)).subscribe(() => {
      this.isLoginPage = this.isAuthPage();
      this.updateBackButton();
      this.loadUserName();
      if (this.router.url === '/login' && this.authStorage.isAuthenticated()) {
        void this.router.navigateByUrl('/today');
        return;
      }
      if (!this.isLoginPage && this.authStorage.isAuthenticated()) this.preloadCareData();
    });

    if (this.authStorage.isAuthenticated() && !this.isLoginPage) {
      this.preloadCareData();
    }

    if (this.router.url === '/login' && this.authStorage.isAuthenticated()) {
      void this.router.navigateByUrl('/today');
    }

    if (typeof window !== 'undefined') {
      this.darkMode = window.localStorage.getItem('remember-dark-mode') === 'true';
      document.documentElement.classList.toggle('dark-mode', this.darkMode);
    }
  }

  private isAuthPage(url = this.router.url): boolean {
    return url === '/login' || url === '/signup';
  }

  private updateBackButton() {
    this.showBackButton = !this.isLoginPage && this.router.url !== '/today';
  }

  goBack() {
    if (typeof window !== 'undefined' && window.history.length > 1) {
      window.history.back();
      return;
    }
    this.router.navigateByUrl('/today');
  }

  private loadUserName() {
    const storedName = this.authStorage.getUserName()?.trim();
    if (storedName) this.userName = storedName;
  }

  private getDailyPhrase(): string {
    const date = new Date();
    const key = date.getFullYear() * 10000 + (date.getMonth() + 1) * 100 + date.getDate();
    return this.dailyPhrases[key % this.dailyPhrases.length];
  }

  private preloadCareData() {
    // Começa o carregamento enquanto a navegação acontece.
    // As páginas de Notas e Medicamentos compartilham essas mesmas requisições.
    this.api.notes().subscribe({ error: () => {} });
    this.api.medications().subscribe({ error: () => {} });
  }

  toggleMobileMenu() {
    // Em telas menores, o botão controla o menu lateral como uma gaveta.
    // Em desktop largo, mantém o comportamento de recolher/expandir.
    if (typeof window !== 'undefined' && window.innerWidth <= 1100) {
      this.mobileMenuOpen = !this.mobileMenuOpen;
      this.sidebarCollapsed = false;
      return;
    }

    this.sidebarCollapsed = !this.sidebarCollapsed;
    this.mobileMenuOpen = false;
  }

  closeMobileMenu() {
    this.mobileMenuOpen = false;
  }

  logout() {
    this.api.logout().subscribe({ error: () => {} });
    this.authStorage.clearSession();
    this.router.navigateByUrl('/login');
  }

  openSosDialog() {
    this.sosDialogOpen = true;
    this.sosError = '';
    this.sosOutcome = '';
    this.sosAccepted = null;
    this.loadEmergencyAlertHistory();
  }

  closeSosDialog() {
    if (this.sosSending) return;
    this.sosDialogOpen = false;
  }

  sendEmergencyHelp() {
    if (this.sosSending) return;
    this.sosSending = true;
    this.sosError = '';
    this.sosOutcome = '';
    this.sosAccepted = null;
    this.api.requestEmergencyHelp().subscribe({
      next: result => {
        this.sosOutcome = result.message;
        this.sosAccepted = result.accepted;
        this.sosSending = false;
        this.loadEmergencyAlertHistory();
      },
      error: error => {
        console.error('Erro ao pedir ajuda:', error);
        this.sosSending = false;
        this.sosError = 'Não foi possível enviar o pedido. Verifique a conexão e o contato de emergência.';
      }
    });
  }

  loadEmergencyAlertHistory() {
    this.sosHistoryLoading = true;
    this.api.emergencyAlertHistory().subscribe({
      next: history => {
        this.sosHistory = history;
        this.sosHistoryLoading = false;
      },
      error: error => {
        console.error('Erro ao carregar histórico de alertas:', error);
        this.sosHistoryLoading = false;
        this.sosError = 'Não foi possível carregar o histórico de alertas.';
      }
    });
  }

  formatAlertTime(value: string) {
    return new Intl.DateTimeFormat('pt-BR', {
      day: '2-digit',
      month: '2-digit',
      year: 'numeric',
      hour: '2-digit',
      minute: '2-digit'
    }).format(new Date(value));
  }

  alertChannelLabel(channel: EmergencyAlertStatus['channel']) {
    return channel === 'whatsapp' ? 'WhatsApp' : channel === 'email' ? 'E-mail' : 'Sem canal';
  }

  alertStatusLabel(status: EmergencyAlertStatus['status']) {
    return status === 'sent' ? 'Enviado' : status === 'pending' ? 'Pendente' : 'Falha';
  }

  alertTypeLabel(type: string) {
    if (type === 'manual_sos') return 'Pedido manual de ajuda';
    if (type === 'medication late') return 'Dose não confirmada';
    if (type === 'urgent event created') return 'Compromisso importante adicionado';
    if (type === 'urgent event reminder') return 'Lembrete de compromisso';
    return 'Alerta automático';
  }

  openScreenPreferences() {
    if (typeof window === 'undefined') return;

    this.closeMobileMenu();
    const openPreferences = () => {
      window.dispatchEvent(new CustomEvent('open-screen-preferences'));
    };

    // A janela de personalização é renderizada pela tela Diário. Se o usuário
    // clicar no menu enquanto estiver no Mensal/Semana, primeiro ativa o Diário
    // e só então dispara o evento, evitando que ele seja perdido sem um ouvinte.
    if (this.router.url !== '/today') {
      this.router.navigateByUrl('/today').then(navigated => {
        if (navigated) openPreferences();
      });
      return;
    }

    openPreferences();
  }

  toggleDarkMode() {
    this.darkMode = !this.darkMode;
    if (typeof window !== 'undefined') {
      window.localStorage.setItem('remember-dark-mode', String(this.darkMode));
      document.documentElement.classList.toggle('dark-mode', this.darkMode);
    }
  }

  performSearch() {
    const q = this.searchText.trim();
    if (!q) { this.searchResults = []; return; }
    this.api.search(q).subscribe({next: r => this.searchResults = r, error: () => this.searchResults = []});
  }

  navSections = [
    {
      title: 'PLANEJAR',
      items: [
        { label: 'Diário', icon: 'today', route: '/today' },
        { label: 'Semana', icon: 'view_week', route: '/weekly-planner' },
        { label: 'Mensal', icon: 'calendar_month', route: '/monthly-planner' }
      ]
    },
    {
      title: 'CUIDAR',
      items: [
        { label: 'Bloco de Notas', icon: 'edit_note', route: '/notes' },
        { label: 'Hábitos', icon: 'check_circle', route: '/habits' },
        { label: 'Medicamentos', icon: 'medication', route: '/medications' }
      ]
    },
    {
      title: 'ACOMPANHAR',
      items: [
        { label: 'Resumo semanal', icon: 'summarize', route: '/weekly-summary' }
      ]
    }
  ];
}