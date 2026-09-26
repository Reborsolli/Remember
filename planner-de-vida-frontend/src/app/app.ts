import { Component, inject } from '@angular/core';
import { RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { MatIconModule } from '@angular/material/icon';
import { FormsModule } from '@angular/forms';
import { ApiService } from './core/api.service';

@Component({
  selector:'app-root',
  standalone:true,
  imports:[RouterOutlet,RouterLink,RouterLinkActive,MatIconModule,FormsModule],
  templateUrl:'./app.html',
  styleUrl:'./app.scss'
})
export class App {
  private api = inject(ApiService);
  searchText = '';
  searchResults: {type:string,title:string,route:string}[] = [];
  darkMode = false;
  mobileMenuOpen = false;

  constructor() {
    if (typeof window !== 'undefined') {
      this.darkMode = window.localStorage.getItem('remember-dark-mode') === 'true';
      document.documentElement.classList.toggle('dark-mode', this.darkMode);
    }
  }

  toggleMobileMenu() {
    this.mobileMenuOpen = !this.mobileMenuOpen;
  }

  closeMobileMenu() {
    this.mobileMenuOpen = false;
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

  navSections=[
    {title:'',items:[
      {label:'Hoje',icon:'home',route:'/today'},
      {label:'Semana',icon:'view_week',route:'/weekly-planner'},
      {label:'Mês',icon:'calendar_month',route:'/monthly-planner'}]},
    {title:'PLANEJAMENTO',items:[
      {label:'Metas',icon:'flag',route:'/goals'},
      {label:'Hábitos',icon:'check_circle',route:'/habits'},
      {label:'Notas',icon:'description',route:'/notes'}]},
    {title:'ACOMPANHAMENTO',items:[
      {label:'Métricas',icon:'bar_chart',route:'/metric'}]}
  ];
}