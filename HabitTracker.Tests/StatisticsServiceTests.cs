using HabitTracker.Services;
using Microsoft.VisualStudio.TestTools.UnitTesting;

namespace HabitTracker.Tests
{
    /// <summary>
    /// Тесты расчёта статистики: стрики, процент выполнения, активность.
    /// Методы чистые, поэтому тестам не нужна база данных.
    /// </summary>
    [TestClass]
    public class StatisticsServiceTests
    {
        // Фиксированная дата «сегодня» — чтобы тесты были предсказуемыми
        private static readonly DateTime Today = new(2026, 12, 10);

        // ---------- CurrentStreak ----------

        [TestMethod]
        public void CurrentStreak_EmptyList_ReturnsZero()
        {
            var result = StatisticsService.CurrentStreak(Enumerable.Empty<DateTime>(), Today);
            Assert.AreEqual(0, result);
        }

        [TestMethod]
        public void CurrentStreak_ConsecutiveDays_CountsStreak()
        {
            // Три дня подряд, включая сегодня
            var dates = new[] { Today, Today.AddDays(-1), Today.AddDays(-2) };
            var result = StatisticsService.CurrentStreak(dates, Today);
            Assert.AreEqual(3, result);
        }

        [TestMethod]
        public void CurrentStreak_GapYesterday_StillCounts()
        {
            // Последняя отметка вчера (сегодня ещё не отметил) — серия не сброшена
            var dates = new[] { Today.AddDays(-1), Today.AddDays(-2), Today.AddDays(-3) };
            var result = StatisticsService.CurrentStreak(dates, Today);
            Assert.AreEqual(3, result);
        }

        [TestMethod]
        public void CurrentStreak_StaleAnchor_ReturnsZero()
        {
            // Последняя отметка давно — серия сброшена
            var dates = new[] { Today.AddDays(-5), Today.AddDays(-6) };
            var result = StatisticsService.CurrentStreak(dates, Today);
            Assert.AreEqual(0, result);
        }

        [TestMethod]
        public void CurrentStreak_BreakInMiddle_StopsAtGap()
        {
            // Сегодня и вчера есть, но позавчера пропуск — серия = 2
            var dates = new[] { Today, Today.AddDays(-1), Today.AddDays(-4) };
            var result = StatisticsService.CurrentStreak(dates, Today);
            Assert.AreEqual(2, result);
        }

        [TestMethod]
        public void CurrentStreak_DuplicatesInSameDay_CountedOnce()
        {
            // Две отметки за один день не должны ломать счёт
            var dates = new[] { Today, Today, Today.AddDays(-1) };
            var result = StatisticsService.CurrentStreak(dates, Today);
            Assert.AreEqual(2, result);
        }

        // ---------- MaxStreak ----------

        [TestMethod]
        public void MaxStreak_EmptyList_ReturnsZero()
        {
            var result = StatisticsService.MaxStreak(Enumerable.Empty<DateTime>());
            Assert.AreEqual(0, result);
        }

        [TestMethod]
        public void MaxStreak_PicksLongestRun()
        {
            // Два отрезка: 4 дня подряд и 2 дня подряд — максимум должен быть 4
            var dates = new[]
            {
                Today, Today.AddDays(-1), Today.AddDays(-2), Today.AddDays(-3),
                Today.AddDays(-10), Today.AddDays(-11)
            };
            var result = StatisticsService.MaxStreak(dates);
            Assert.AreEqual(4, result);
        }

        [TestMethod]
        public void MaxStreak_SingleDate_ReturnsOne()
        {
            var result = StatisticsService.MaxStreak(new[] { Today });
            Assert.AreEqual(1, result);
        }

        // ---------- CompletionPercent ----------

        [TestMethod]
        public void CompletionPercent_HalfDays_ReturnsSixty()
        {
            // 5 дней (10.12–14.12), отмечено 3 — это 60%
            var start = new DateTime(2026, 12, 10);
            var today = new DateTime(2026, 12, 14);
            var dates = new[] { new DateTime(2026, 12, 10), new DateTime(2026, 12, 11), new DateTime(2026, 12, 12) };
            var result = StatisticsService.CompletionPercent(dates, start, today);
            Assert.AreEqual(60.0, result);
        }

        [TestMethod]
        public void CompletionPercent_NoCompletions_ReturnsZero()
        {
            var result = StatisticsService.CompletionPercent(
                Enumerable.Empty<DateTime>(), new DateTime(2026, 12, 1), new DateTime(2026, 12, 10));
            Assert.AreEqual(0.0, result);
        }

        [TestMethod]
        public void CompletionPercent_EndBeforeStart_ReturnsZero()
        {
            // Невалидный ввод: «сегодня» раньше начала — не падаем
            var result = StatisticsService.CompletionPercent(
                new[] { new DateTime(2026, 12, 5) }, new DateTime(2026, 12, 10), new DateTime(2026, 12, 1));
            Assert.AreEqual(0.0, result);
        }

        // ---------- CompletionsForLastDays ----------

        [TestMethod]
        public void CompletionsForLastDays_CountsOnlyWindow()
        {
            // Окно 7 дней: считаем только отметки внутри [сегодня-6 .. сегодня]
            var dates = new[]
            {
                Today,
                Today.AddDays(-3),
                Today.AddDays(-6),  // крайняя граница окна — входит
                Today.AddDays(-7)   // на день раньше — не входит
            };
            var result = StatisticsService.CompletionsForLastDays(dates, 7, Today);
            Assert.AreEqual(3, result);
        }

        [TestMethod]
        public void CompletionsForLastDays_EmptyList_ReturnsZero()
        {
            var result = StatisticsService.CompletionsForLastDays(Enumerable.Empty<DateTime>(), 7, Today);
            Assert.AreEqual(0, result);
        }
    }
}