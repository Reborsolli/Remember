import { Component, inject } from '@angular/core';
import { ApiService, Habit } from '../../core/api.service';
@Component({selector:'app-habits',standalone:true,templateUrl:'./habits.html',styleUrl:'./habits.scss'})
export class Habits { api=inject(ApiService);items:Habit[]=[];constructor(){this.load()}load(){this.api.habits().subscribe(x=>this.items=x)}add(){const name=prompt('Nome do hábito:');if(!name)return;this.api.createHabit({name,active:true}).subscribe(()=>this.load())}}
