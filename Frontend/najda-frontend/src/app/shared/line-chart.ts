import { afterNextRender, Component, effect, ElementRef, input, OnDestroy, viewChild } from '@angular/core';
import { Chart, registerables } from 'chart.js';

Chart.register(...registerables);

/**
 * Graphique réutilisable (Chart.js) : courbe lissée, seuils min/max en pointillés,
 * légende, heures en abscisse et infobulles avec l'unité.
 */
@Component({
  selector: 'app-line-chart',
  template: `<div class="wrapper" [style.height.px]="height()"><canvas #canvas></canvas></div>`,
  styles: `.wrapper { position: relative; }`,
})
export class LineChart implements OnDestroy {
  readonly labels = input.required<string[]>();
  readonly values = input.required<(number | null)[]>();
  readonly label = input('');
  readonly unit = input('');
  readonly color = input('#f4775b');
  readonly height = input(190);
  readonly showLegend = input(true);
  readonly min = input<number | null>(null);
  readonly max = input<number | null>(null);
  readonly suggestedMin = input<number | undefined>(undefined);
  readonly suggestedMax = input<number | undefined>(undefined);

  private readonly canvas = viewChild.required<ElementRef<HTMLCanvasElement>>('canvas');
  private chart?: Chart;

  constructor() {
    afterNextRender(() => {
      this.chart = new Chart(this.canvas().nativeElement, {
        type: 'line',
        data: { labels: [], datasets: [] },
        options: {
          responsive: true,
          maintainAspectRatio: false,
          animation: false,
          interaction: { mode: 'index', intersect: false },
          plugins: {
            legend: {
              display: this.showLegend(),
              position: 'bottom',
              align: 'start',
              labels: { boxWidth: 18, boxHeight: 2, color: '#849097', font: { size: 11 }, padding: 12 },
            },
            tooltip: {
              backgroundColor: '#263238',
              padding: 10,
              cornerRadius: 10,
              titleFont: { size: 11 },
              bodyFont: { size: 12 },
              callbacks: {
                label: (ctx) => ` ${ctx.dataset.label} : ${ctx.formattedValue} ${this.unit()}`,
              },
            },
          },
          scales: {
            x: {
              grid: { display: false },
              border: { display: false },
              ticks: { maxTicksLimit: 6, color: '#849097', font: { size: 11 }, maxRotation: 0 },
            },
            y: {
              grid: { color: '#f3f2f0' },
              border: { display: false },
              ticks: { maxTicksLimit: 5, color: '#849097', font: { size: 11 } },
            },
          },
        },
      });
      this.update();
    });
    effect(() => this.update());
  }

  private update(): void {
    // lire tous les signaux pour que l'effet se relance quand ils changent
    const labels = this.labels();
    const values = this.values();
    const min = this.min();
    const max = this.max();
    const color = this.color();
    const label = this.label();
    if (!this.chart) {
      return;
    }
    const thresholdLine = (value: number, name: string) => ({
      label: name,
      data: labels.map(() => value),
      borderColor: '#c9c6c1',
      backgroundColor: '#c9c6c1',
      borderDash: [5, 5],
      borderWidth: 1.2,
      pointRadius: 0,
      pointHoverRadius: 0,
      fill: false,
    });

    const ctx = this.canvas().nativeElement.getContext('2d');
    const gradient = ctx?.createLinearGradient(0, 0, 0, this.height());
    gradient?.addColorStop(0, color + '33');
    gradient?.addColorStop(1, color + '00');

    this.chart.data.labels = labels;
    this.chart.data.datasets = [
      {
        label,
        data: values,
        borderColor: color,
        backgroundColor: gradient ?? color + '22',
        borderWidth: 2,
        pointRadius: 0,
        pointHoverRadius: 4,
        pointHoverBackgroundColor: color,
        tension: 0.4,
        fill: true,
        spanGaps: true,
      },
      ...(min !== null ? [thresholdLine(min, 'Seuil min')] : []),
      ...(max !== null ? [thresholdLine(max, 'Seuil max')] : []),
    ];
    const y = this.chart.options.scales!['y'] ?? {};
    this.chart.options.scales!['y'] = { ...y, suggestedMin: this.suggestedMin(), suggestedMax: this.suggestedMax() };
    this.chart.update();
  }

  ngOnDestroy(): void {
    this.chart?.destroy();
  }
}
