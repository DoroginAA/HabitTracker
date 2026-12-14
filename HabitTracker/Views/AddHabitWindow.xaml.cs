using HabitTracker.ViewModels;
using System.Windows;

namespace HabitTracker.Views
{
    /// <summary>
    /// Окно добавления/редактирования привычки.
    /// </summary>
    public partial class AddHabitWindow : Window
    {
        public AddHabitWindow()
        {
            InitializeComponent();

            var vm = new AddHabitViewModel();
            vm.RequestClose += () => this.Close();
            DataContext = vm;
        }
    }
}