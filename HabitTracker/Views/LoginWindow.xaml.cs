using HabitTracker.ViewModels;
using Microsoft.Extensions.DependencyInjection;
using System.Windows;
using System.Windows.Controls;

namespace HabitTracker.Views
{
    /// <summary>
    /// Окно входа и регистрации.
    /// </summary>
    public partial class LoginWindow : Window
    {
        public LoginWindow()
        {
            InitializeComponent();

            // Фасад берём из контейнера внедрения зависимостей
            var facade = App.ServiceProvider.GetRequiredService<HabitTracker.Facades.AppFacade>();
            var vm = new LoginViewModel(facade);
            vm.LoginSucceeded += user =>
            {
                App.OpenMainWindow(user);
                this.Close();
            };

            DataContext = vm;
        }

        /// <summary>
        /// Переключение вкладок: регистрация — вторая вкладка, вход — первая.
        /// Без этого флаг режима не менялся и кнопка «Зарегистрироваться»
        /// выполняла логику входа («Неверный email или пароль»).
        /// </summary>
        private void Tabs_SelectionChanged(object sender, SelectionChangedEventArgs e)
        {
            if (DataContext is LoginViewModel vm)
            {
                vm.IsRegisterMode = Tabs.SelectedIndex == 1;
                vm.ErrorMessage = "";
            }
        }
    }
}