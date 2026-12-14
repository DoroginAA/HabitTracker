using HabitTracker.ViewModels;
using Microsoft.Extensions.DependencyInjection;
using System.Windows;

namespace HabitTracker.Views
{
    /// <summary>
    /// Главное окно приложения.
    /// </summary>
    public partial class MainWindow : Window
    {
        public MainWindow()
        {
            InitializeComponent();

            // VM собирается через DI: все сервисы уже зарегистрированы в App
            DataContext = App.ServiceProvider.GetRequiredService<MainViewModel>();
        }
    }
}