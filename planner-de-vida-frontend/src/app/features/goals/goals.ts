import { Component, inject } from '@angular/core';
import { ApiService, Goal } from '../../core/api.service';
@Component({selector:'app-goals',standalone:true,templateUrl:'./goals.html',styleUrl:'./goals.scss'})
export class Goals {
 api=inject(ApiService); items:Goal[]=[]; constructor(){this.load();}
 load(){this.api.goals().subscribe(x=>this.items=x);}
 add(){const title=prompt('Nome da meta:');if(!title)return;this.api.createGoal({title,progress:0,completed:false}).subscribe(()=>this.load());}
 toggle(x:Goal){this.api.updateGoal(x.id,{...x,completed:!x.completed,progress:x.completed?100:x.progress}).subscribe(()=>this.load());}
}
