import { afterNextRender, Component, effect, ElementRef, input, OnDestroy, viewChild } from '@angular/core';
import { Chart, registerables } from 'chart.js';

Chart.register(...registerables);

/** Graphique en courbe réutilisable (Chart.js), avec zones de seuil min/max facultatives */
@Component({
  selector: 'app-line-chart',
  template: `<div class="wrapper"><canvas #canvas></canvas></div>`,
  styles: `.wrapper { position: relative; height: 220px; }`,
})
export class LineChart implements OnDestroy {
  readonly labels = input.required<string[]>();
  readonly values = input.required<(number | null)[]>();
  readonly label = input('');
  readonly color = input('#c62828');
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
          plugins: { legend: { display: true, position: 'bottom' } },
          scales: { x: { ticks: { maxTicksLimit: 8 } } },
        },
      });
      this.update();
    });
    effect(() => this.update());
  }

  private update(): void {
    // lire les signaux à chaque passage pour que l'effet se relance quand ils changent
    const labels = this.labels();
    const values = this.values();
    const min = this.min();
    const max = this.max();
    const color = this.color();
    if (!this.chart) {
      return;
    }
    const thresholdLine = (value: number, name: string) => ({
      label: name,
      data: labels.map(() => value),
      borderColor: '#9e9e9e',
      borderDash: [6, 4],
      borderWidth: 1,
      pointRadius: 0,
      fill: false,
    });
    this.chart.data.labels = labels;
    this.chart.data.datasets = [
      {
        label: this.label(),
        data: values,
        borderColor: color,
        backgroundColor: color + '22',
        borderWidth: 2,
        pointRadius: 2,
        tension: 0.3,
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
