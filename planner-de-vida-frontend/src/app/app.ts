import { Component, inject } from '@angular/core';
import { NavigationEnd, Router } from '@angular/router';
import { filter } from 'rxjs/operators';
import { forkJoin } from 'rxjs';
import { RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { MatIconModule } from '@angular/material/icon';
import { FormsModule } from '@angular/forms';
import { ApiService, EmergencyAlertStatus, EmergencyContactSettings, UserProfile } from './core/api.service';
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
  profileDialogOpen = false;
  profileLoading = false;
  profileLoaded = false;
  profileSaving = false;
  accountDeleting = false;
  profileError = '';
  profile: UserProfile = { fullName: '', dateOfBirth: null, diagnoses: '' };
  profileEmergencyContact: EmergencyContactSettings = {
    contactName: '',
    phoneE164: '',
    emailAddress: '',
    enabled: false,
    consent: false,
    notifyWhatsapp: false,
    notifyEmail: false,
    notifyMedicationLate: false,
    notifyUrgentEvents: false,
    medicationLateMinutes: 30,
    urgentReminderMinutes: 60,
    timeZone: '',
    whatsappConfigured: false,
    emailConfigured: false
  };

  get userInitial(): string {
    return (this.userName.trim().charAt(0) || 'U').toUpperCase();
  }

  get maxDateOfBirth(): string {
    return this.api.isoToday();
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
    return url === '/login' || url === '/signup' || url === '/confirm-email' || url === '/password-reset';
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

  openProfileDialog() {
    this.profileDialogOpen = true;
    this.profileError = '';
    this.profileLoaded = false;
    this.profileLoading = true;
    forkJoin({
      profile: this.api.userProfile(),
      emergencyContact: this.api.emergencyContactSettings()
    }).subscribe({
      next: ({ profile, emergencyContact }) => {
        this.profile = {
          ...profile,
          dateOfBirth: profile.dateOfBirth || null
        };
        this.userName = profile.fullName;
        this.authStorage.updateUserName(profile.fullName);
        this.profileEmergencyContact = {
          ...emergencyContact,
          timeZone: emergencyContact.timeZone || this.browserTimeZone()
        };
        this.profileLoading = false;
        this.profileLoaded = true;
      },
      error: error => {
        console.error('Erro ao carregar perfil e contato de emergência:', error);
        this.profileLoading = false;
        this.profileError = 'Não foi possível carregar o perfil e as preferências. Tente novamente.';
      }
    });
  }

  retryProfileLoad() {
    if (!this.profileLoading) this.openProfileDialog();
  }

  closeProfileDialog() {
    if (this.profileSaving) return;
    this.profileDialogOpen = false;
    this.profileError = '';
  }

  saveProfileAndEmergencySettings() {
    const fullName = this.profile.fullName.trim();
    const diagnoses = this.profile.diagnoses.trim();
    const phoneE164 = this.profileEmergencyContact.phoneE164.trim().replace(/[\s()-]/g, '');
    const emailAddress = this.profileEmergencyContact.emailAddress.trim().toLowerCase();
    if (fullName.length < 2 || fullName.length > 120) {
      this.profileError = 'Informe seu nome completo (até 120 caracteres).';
      return;
    }
    if (this.profile.dateOfBirth && this.profile.dateOfBirth > this.api.isoToday()) {
      this.profileError = 'A data de nascimento não pode estar no futuro.';
      return;
    }
    if (diagnoses.length > 2000) {
      this.profileError = 'Os diagnósticos devem ter até 2000 caracteres.';
      return;
    }
    if (phoneE164 && !/^\+[1-9]\d{7,14}$/.test(phoneE164)) {
      this.profileError = 'Confira o WhatsApp no formato internacional, por exemplo +55 11 99999-9999.';
      return;
    }
    if (emailAddress && !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(emailAddress)) {
      this.profileError = 'Informe um e-mail válido para o contato de emergência.';
      return;
    }
    const selectedChannelHasAddress =
      (this.profileEmergencyContact.notifyWhatsapp && !!phoneE164) ||
      (this.profileEmergencyContact.notifyEmail && !!emailAddress);
    if (this.profileEmergencyContact.enabled &&
      (!this.profileEmergencyContact.contactName.trim() || !selectedChannelHasAddress || !this.profileEmergencyContact.consent)) {
      this.profileError = 'Para ativar os avisos, informe o contato, escolha um canal com endereço cadastrado e confirme a autorização.';
      return;
    }
    if (this.profileEmergencyContact.medicationLateMinutes < 5 ||
      this.profileEmergencyContact.medicationLateMinutes > 240 ||
      this.profileEmergencyContact.urgentReminderMinutes < 5 ||
      this.profileEmergencyContact.urgentReminderMinutes > 1440) {
      this.profileError = 'Confira os tempos dos avisos: dose entre 5 e 240 minutos; compromisso entre 5 minutos e 24 horas.';
      return;
    }

    this.profileSaving = true;
    this.profileError = '';
    const profilePayload: UserProfile = {
      fullName,
      dateOfBirth: this.profile.dateOfBirth || null,
      diagnoses
    };
    const emergencyContactPayload: Omit<EmergencyContactSettings, 'whatsappConfigured' | 'emailConfigured'> = {
      contactName: this.profileEmergencyContact.contactName.trim(),
      phoneE164,
      emailAddress,
      enabled: this.profileEmergencyContact.enabled,
      consent: this.profileEmergencyContact.consent,
      notifyWhatsapp: this.profileEmergencyContact.notifyWhatsapp,
      notifyEmail: this.profileEmergencyContact.notifyEmail,
      notifyMedicationLate: this.profileEmergencyContact.notifyMedicationLate,
      notifyUrgentEvents: this.profileEmergencyContact.notifyUrgentEvents,
      medicationLateMinutes: this.profileEmergencyContact.medicationLateMinutes,
      urgentReminderMinutes: this.profileEmergencyContact.urgentReminderMinutes,
      timeZone: this.profileEmergencyContact.timeZone || this.browserTimeZone()
    };

    this.api.saveUserProfile(profilePayload).subscribe({
      next: savedProfile => {
        this.profile = { ...savedProfile, dateOfBirth: savedProfile.dateOfBirth || null };
        this.userName = savedProfile.fullName;
        this.authStorage.updateUserName(savedProfile.fullName);
        this.api.saveEmergencyContactSettings(emergencyContactPayload).subscribe({
          next: settings => {
            this.profileEmergencyContact = settings;
            this.profileSaving = false;
            this.profileDialogOpen = false;
          },
          error: error => {
            console.error('Erro ao salvar preferências de contato de emergência:', error);
            this.profileSaving = false;
            this.profileError = 'Seu perfil foi salvo, mas não foi possível salvar o contato e os avisos. Confira os dados e tente novamente.';
          }
        });
      },
      error: error => {
        console.error('Erro ao salvar perfil:', error);
        this.profileSaving = false;
        this.profileError = 'Não foi possível salvar o perfil. Confira os dados e tente novamente.';
      }
    });
  }

  private browserTimeZone(): string {
    return Intl.DateTimeFormat().resolvedOptions().timeZone || 'America/Sao_Paulo';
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

  onNavItemClick(item: { route: string; fragment?: string }) {
    this.closeMobileMenu();
    const fragment = item.fragment;

    if (!fragment || this.router.url.split('#')[0] !== item.route || typeof window === 'undefined') {
      return;
    }

    window.setTimeout(() => {
      const target = document.getElementById(fragment);
      if (target) window.scrollBy({ top: target.getBoundingClientRect().top - 140, behavior: 'smooth' });
    }, 150);
  }

  logout() {
    this.api.logout().subscribe({ error: () => {} });
    this.authStorage.clearSession();
    this.router.navigateByUrl('/login');
  }

  deleteAccount() {
    if (this.accountDeleting) return;
    if (!window.confirm('Excluir sua conta permanentemente da Rê.Member? Essa ação não pode ser desfeita.')) return;

    this.accountDeleting = true;
    this.profileError = '';
    this.api.deleteAccount().subscribe({
      next: () => {
        this.accountDeleting = false;
        this.profileDialogOpen = false;
        this.authStorage.clearSession();
        void this.router.navigateByUrl('/signup');
      },
      error: () => {
        this.accountDeleting = false;
        this.profileError = 'Não foi possível excluir a conta. Tente novamente.';
      }
    });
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

  navSections: {
    title: string;
    items: { label: string; icon: string; route: string; fragment?: string }[];
  }[] = [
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
        { label: 'Minhas rotinas', icon: 'checklist', route: '/today', fragment: 'my-routines' },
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