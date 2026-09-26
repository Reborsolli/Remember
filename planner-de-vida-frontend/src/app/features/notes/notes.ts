import { Component, inject } from '@angular/core';
import { ApiService, Note } from '../../core/api.service';
@Component({selector:'app-notes',standalone:true,templateUrl:'./notes.html',styleUrl:'./notes.scss'})
export class Notes {api=inject(ApiService);items:Note[]=[];constructor(){this.load()}load(){this.api.notes().subscribe(x=>this.items=x)}add(){const title=prompt('Título da nota:');if(!title)return;const content=prompt('Conteúdo da nota:')||'';this.api.createNote({title,content}).subscribe(()=>this.load())}}
