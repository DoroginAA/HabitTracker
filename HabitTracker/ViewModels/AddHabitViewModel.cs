using CommunityToolkit.Mvvm.ComponentModel;
using CommunityToolkit.Mvvm.Input;
using HabitTracker.Helpers;
using HabitTracker.Models;
using HabitTracker.Services;
using Microsoft.Extensions.DependencyInjection;
using System;
using System.Collections.ObjectModel;
using System.Linq;

namespace HabitTracker.ViewModels
{
    /// <summary>
    /// Модель представления окна добавления/редактирования привычки.
    /// </summary>
    public partial class AddHabitViewModel : ObservableObject
    {
        private readonly HabitService _habitService;
        private readonly CategoryService _categoryService;
        private readonly long _userId;
        private readonly Habit? _habitToEdit;

        public ObservableCollection<Category> Categories { get; } = new();

        [ObservableProperty] private string _name = string.Empty;
        [ObservableProperty] private string _description = string.Empty;
        [ObservableProperty] private Category? _selectedCategory;
        [ObservableProperty] private int _selectedFrequencyIndex = 0;
        [ObservableProperty] private int _selectedTypeIndex = 0;
        [ObservableProperty] private string _targetValue = string.Empty;
        [ObservableProperty] private string _targetUnit = string.Empty;
        [ObservableProperty] private DateTime? _startDate = DateTime.Now;
        [ObservableProperty] private DateTime? _endDate;

        public AddHabitViewModel()
        {
            _userId = AppState.CurrentUser?.UserId ?? 0;
            _habitToEdit = AppState.HabitToEdit;

            _habitService = App.ServiceProvider.GetRequiredService<HabitService>();
            _categoryService = App.ServiceProvider.GetRequiredService<CategoryService>();

            LoadCategories();

            if (_habitToEdit != null) FillFields();
        }

        private void LoadCategories()
        {
            Categories.Clear();

            // Пустая запись «Без категории»: CategoryId = 0 → в БД уходит NULL
            Categories.Add(new Category { CategoryId = 0, Name = "Без категории" });

            var cats = _categoryService.GetUserCategories(_userId);
            foreach (var c in cats) Categories.Add(c);

            if (_habitToEdit == null) SelectedCategory = Categories[0];
        }

        private void FillFields()
        {
            if (_habitToEdit == null) return; // Заполняем только в режиме редактирования

            Name = _habitToEdit.Name;
            Description = _habitToEdit.Description ?? string.Empty;
            TargetValue = _habitToEdit.TargetValue?.ToString() ?? string.Empty;
            TargetUnit = _habitToEdit.TargetUnit ?? string.Empty;
            StartDate = _habitToEdit.StartDate;
            EndDate = _habitToEdit.EndDate;
            SelectedFrequencyIndex = _habitToEdit.FrequencyTypeId == 1 ? 0 : 1;
            SelectedTypeIndex = _habitToEdit.HabitTypeId == 1 ? 0 : 1;

            SelectedCategory = Categories.FirstOrDefault(c => c.CategoryId == _habitToEdit.CategoryId) ?? Categories.FirstOrDefault();
        }

        /// <summary>Сохранить привычку и закрыть окно.</summary>
        [RelayCommand]
        private void Save()
        {
            if (string.IsNullOrWhiteSpace(Name)) return;

            decimal? target = decimal.TryParse(TargetValue, out var val) ? val : null;

            // «Без категории» (CategoryId = 0) сохраняем как NULL
            long? categoryId = SelectedCategory != null && SelectedCategory.CategoryId != 0
                ? SelectedCategory.CategoryId
                : (long?)null;

            if (_habitToEdit == null)
            {
                _habitService.CreateHabit(Name, _userId, categoryId,
                    SelectedFrequencyIndex + 1, SelectedTypeIndex + 1, Description, target, TargetUnit);
            }
            else
            {
                _habitToEdit.Name = Name;
                _habitToEdit.Description = Description;
                _habitToEdit.CategoryId = categoryId;
                _habitToEdit.FrequencyTypeId = SelectedFrequencyIndex + 1;
                _habitToEdit.HabitTypeId = SelectedTypeIndex + 1;
                _habitToEdit.TargetValue = target;
                _habitToEdit.TargetUnit = TargetUnit;
                _habitToEdit.StartDate = StartDate ?? DateTime.Now;
                _habitToEdit.EndDate = EndDate;
                _habitService.UpdateHabit(_habitToEdit);
            }

            AppState.HabitToEdit = null;
            RequestClose?.Invoke();
        }

        /// <summary>Отмена — просто закрыть окно.</summary>
        [RelayCommand]
        private void Cancel()
        {
            AppState.HabitToEdit = null;
            RequestClose?.Invoke();
        }

        /// <summary>View подписывается на это событие, чтобы закрыться.</summary>
        public event Action? RequestClose;
    }
}