import {Component,inject} from '@angular/core';import {ApiService,LifeWheelScore} from '../../core/api.service';
@Component({selector:'app-life-wheel',standalone:true,templateUrl:'./life-wheel.html',styleUrl:'./life-wheel.scss'})
export class LifeWheel{api=inject(ApiService);items:LifeWheelScore[]=[];constructor(){this.load()}load(){this.api.lifeWheel().subscribe(x=>this.items=x)}edit(x:LifeWheelScore){const n=Number(prompt(`Nota para ${x.area} (0-10):`,String(x.score)));if(Number.isNaN(n))return;this.api.updateLifeWheel(x.area,Math.max(0,Math.min(10,n))).subscribe(()=>this.load())}}
