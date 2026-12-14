using HabitTracker.ViewModels;
using Microsoft.Extensions.DependencyInjection;
using System.Windows;

namespace HabitTracker.Views
{
    /// <summary>
    /// Окно управления категориями. Привязывает VM через DataContext.
    /// </summary>
    public partial class ManageCategoriesWindow : Window
    {
        public ManageCategoriesWindow()
        {
            InitializeComponent();

            // VM собирается через DI
            DataContext = App.ServiceProvider.GetRequiredService<ManageCategoriesViewModel>();
        }
    }
}